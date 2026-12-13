"""
Trackly <-> spotDL 4.6.0 on-device Python bridge for Android (Chaquopy).

Manages:
- Environment & native FFmpeg library path wiring
- spotDL SpotifyClient initialization (SpotipyFree or Official Spotify Web API)
- Query & URL resolution (Spotify track/album/playlist/artist, spotify.link,
  YouTube/YT Music URLs, and text search) with resilient public fallbacks
- Real-time progress & cancellation callbacks during spotDL download, FFmpeg
  transcoding, metadata/cover embedding, and .lrc synced lyrics generation
"""

from __future__ import annotations

import asyncio
import json
import logging
import os
import re
import sys
import threading
import types
from pathlib import Path
from typing import Any, Callable, Dict, List, Optional, Tuple, Union
from urllib.parse import urlparse

import certifi
import requests

logger = logging.getLogger("trackly_bridge")

_INIT_LOCK = threading.Lock()
_INITIALIZED = False
_FFMPEG_BRIDGE: Any = None
_QJS_BIN = ""
_FFMPEG_VERSION = ""
_SPOTIFY_MODE = "uninitialized"
_SPOTIFY_READY = False
_CURRENT_CREDS: Tuple[str, str, bool] = ("", "", False)

_SPOTIFY_URL_RE = re.compile(
    r"https?://(?:open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(?:track|album|playlist|artist)/[A-Za-z0-9]+[^\s]*|"
    r"(?:spotify\.link|spoti\.fi)/[A-Za-z0-9]+[^\s]*)"
)
_SPOTIFY_URI_RE = re.compile(r"spotify:(track|album|playlist|artist):([A-Za-z0-9]+)")
_SPOTIFY_PATH_RE = re.compile(
    r"open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?(track|album|playlist|artist)/([A-Za-z0-9]+)"
)
_YOUTUBE_URL_RE = re.compile(
    r"https?://(?:(?:www\.|m\.|music\.)?youtube\.com/[^\s]+|youtu\.be/[^\s]+)"
)
_NEXT_DATA_RE = re.compile(
    r'<script[^>]+id="__NEXT_DATA__"[^>]*>(.*?)</script>', re.DOTALL
)

_BROWSER_HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Linux; Android 16; Pixel 10 Pro) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/132.0.0.0 Mobile Safari/537.36"
    ),
    "Accept-Language": "es-MX,es;q=0.9,en-US;q=0.8,en;q=0.7",
}

_LANG: str = "en"


def set_language(lang: str) -> None:
    """Update active UI language ('es' or 'en') used for progress & metadata strings."""
    global _LANG
    _LANG = "es" if (lang or "").lower().startswith("es") else "en"


def _t(es: str, en: str) -> str:
    return es if _LANG == "es" else en


def _songs_label(count: int) -> str:
    if _LANG == "es":
        return f"{count} canción" if count == 1 else f"{count} canciones"
    return f"{count} song" if count == 1 else f"{count} songs"


class CancelledDownloadError(Exception):
    """Raised when the user cancels a queued/active download."""


def _configure_env(home_dir: str, cache_dir: str) -> None:
    os.makedirs(home_dir, exist_ok=True)
    os.makedirs(cache_dir, exist_ok=True)
    spotdl_cfg = os.path.join(home_dir, ".config", "spotdl")
    os.makedirs(os.path.join(spotdl_cfg, "temp"), exist_ok=True)

    os.environ["HOME"] = home_dir
    os.environ["XDG_CONFIG_HOME"] = os.path.join(home_dir, ".config")
    os.environ["XDG_CACHE_HOME"] = cache_dir
    os.environ["TMPDIR"] = cache_dir

    ca_bundle = certifi.where()
    os.environ["SSL_CERT_FILE"] = ca_bundle
    os.environ["REQUESTS_CA_BUNDLE"] = ca_bundle


def _clean_ffmpeg_args_for_kit(arguments: List[str]) -> List[str]:
    """Strip CLI-only flags from spotDL's ffmpeg args for in-process FFmpegKit execution."""
    cleaned: List[str] = []
    skip_next = False
    for arg in arguments:
        if skip_next:
            skip_next = False
            continue
        if arg in ("-nostdin", "-nostats"):
            continue
        if arg in ("-progress", "-v"):
            skip_next = True
            continue
        cleaned.append(str(arg))
    return cleaned


def _patch_spotdl_ffmpeg(ffmpeg_bridge: Any) -> None:
    """Route spotDL's FFmpeg conversion calls directly to in-process 16KB FFmpegKit JNI."""
    import spotdl.download.downloader as _dl_mod
    import spotdl.utils.ffmpeg as _ff_mod

    orig_build = _ff_mod._build_ffmpeg_arguments

    def _inprocess_convert(
        input_file: Union[Path, Tuple[str, str]],
        output_file: Path,
        ffmpeg: str = "ffmpeg",
        output_format: str = "mp3",
        bitrate: Optional[str] = None,
        ffmpeg_args: Optional[str] = None,
        progress_handler: Optional[Callable[[int], None]] = None,
    ) -> Tuple[bool, Optional[Dict[str, Any]]]:
        if progress_handler:
            try:
                progress_handler(10)
            except Exception:
                pass

        arguments = _clean_ffmpeg_args_for_kit(
            orig_build(input_file, output_file, output_format, bitrate, ffmpeg_args)
        )

        raw_res = ffmpeg_bridge.execute(arguments)
        res = json.loads(str(raw_res))
        if res.get("success"):
            if progress_handler:
                try:
                    progress_handler(100)
                except Exception:
                    pass
            return True, None

        return False, {
            "return_code": res.get("return_code", -1),
            "arguments": arguments,
            "ffmpeg": "FFmpegKit-16KB",
            "version": 6.0,
            "build_year": 2025,
            "error": res.get("output", "FFmpegKit conversion failed"),
        }

    async def _inprocess_async_convert(
        input_file: Union[Path, Tuple[str, str]],
        output_file: Path,
        ffmpeg: str = "ffmpeg",
        output_format: str = "mp3",
        bitrate: Optional[str] = None,
        ffmpeg_args: Optional[str] = None,
        progress_handler: Optional[Callable[[int], None]] = None,
    ) -> Tuple[bool, Optional[Dict[str, Any]]]:
        loop = asyncio.get_running_loop()
        return await loop.run_in_executor(
            None,
            _inprocess_convert,
            input_file,
            output_file,
            ffmpeg,
            output_format,
            bitrate,
            ffmpeg_args,
            progress_handler,
        )

    _ff_mod.is_ffmpeg_installed = lambda ffmpeg="ffmpeg": True
    _ff_mod.get_ffmpeg_path = lambda: Path("ffmpegkit")
    _ff_mod.get_ffmpeg_version = lambda ffmpeg="ffmpeg": (6.0, 2025)
    _ff_mod.convert = _inprocess_convert
    _ff_mod.async_convert = _inprocess_async_convert
    _dl_mod.async_convert = _inprocess_async_convert
    _dl_mod.get_ffmpeg_path = lambda: Path("ffmpegkit")


def _init_spotify_client(
    client_id: str,
    client_secret: str,
    use_official_api: bool,
) -> Tuple[bool, str]:
    global _SPOTIFY_READY, _SPOTIFY_MODE, _CURRENT_CREDS
    from spotdl.utils.config import SPOTIFY_OPTIONS
    from spotdl.utils.spotify import SpotifyClient

    cid = (client_id or "").strip()
    csec = (client_secret or "").strip()
    want_official = bool(use_official_api and cid and csec)

    # Reset singleton if switching configuration
    SpotifyClient._instance = None
    SpotifyClient._use_official_api = False

    if want_official:
        try:
            SpotifyClient.init(
                client_id=cid,
                client_secret=csec,
                user_auth=False,
                no_cache=True,
                headless=True,
                use_official_api=True,
            )
            _SPOTIFY_READY = True
            _SPOTIFY_MODE = "official"
            _CURRENT_CREDS = (cid, csec, True)
            return True, "official"
        except Exception as exc:
            logger.warning("Official Spotify API init failed: %s", exc)

    # Default spotDL 4.6 mode: SpotipyFree (no credentials needed)
    try:
        SpotifyClient.init(
            client_id=cid or SPOTIFY_OPTIONS.get("client_id", ""),
            client_secret=csec or SPOTIFY_OPTIONS.get("client_secret", ""),
            user_auth=False,
            no_cache=True,
            headless=True,
            use_official_api=False,
        )
        _SPOTIFY_READY = True
        _SPOTIFY_MODE = "free"
        _CURRENT_CREDS = (cid, csec, False)
        return True, "free"
    except Exception as exc:
        logger.warning("SpotipyFree init failed, using resilient embed/YTMusic fallback: %s", exc)
        _SPOTIFY_READY = False
        _SPOTIFY_MODE = "fallback"
        _CURRENT_CREDS = (cid, csec, False)
        return False, "fallback"


def _patch_spotdl_js_runtime(qjs_bin: str) -> None:
    """Configure yt-dlp inside spotDL to use bundled 16KB-aligned QuickJS (libqjs.so)."""
    if not qjs_bin or not os.path.isfile(qjs_bin):
        return
    import spotdl.providers.audio.base as _audio_base
    import spotdl.utils.deno as _deno_mod

    def _qjs_options() -> Dict[str, Any]:
        return {
            "js_runtimes": {"quickjs": {"path": qjs_bin}},
            "remote_components": ["ejs:github"],
        }

    _deno_mod.get_local_deno_yt_dlp_options = _qjs_options
    _deno_mod.warn_if_deno_missing = lambda: None
    _audio_base.get_local_deno_yt_dlp_options = _qjs_options
    _audio_base.warn_if_deno_missing = lambda: None


def initialize(
    home_dir: str,
    cache_dir: str,
    ffmpeg_bridge: Any,
    qjs_bin: str = "",
    client_id: str = "",
    client_secret: str = "",
    use_official_api: bool = False,
) -> str:
    """Initialize Python environment, spotDL runtime, SpotifyClient, and in-process FFmpegKit."""
    global _INITIALIZED, _FFMPEG_BRIDGE, _QJS_BIN, _FFMPEG_VERSION

    with _INIT_LOCK:
        _configure_env(home_dir, cache_dir)
        _FFMPEG_BRIDGE = ffmpeg_bridge
        _QJS_BIN = qjs_bin if (qjs_bin and os.path.isfile(qjs_bin)) else ""

        # Stub spotdl.console.web so importing spotdl does not require FastAPI/Uvicorn/Pydantic
        if "spotdl.console.web" not in sys.modules:
            _web_stub = types.ModuleType("spotdl.console.web")
            _web_stub.web = lambda *args, **kwargs: None  # type: ignore[attr-defined]
            sys.modules["spotdl.console.web"] = _web_stub

        # Patch pykakasi.properties.Configurations.data_path to a real filesystem str path
        # (Chaquopy's importlib.resources.files() returns AssetPath which os.path.join rejects)
        try:
            import pykakasi.properties as _pk_props

            _pk_dir = os.path.dirname(os.path.abspath(_pk_props.__file__))
            _pk_props.Configurations.data_path = os.path.join(_pk_dir, "data")
        except Exception as _pk_exc:
            logger.warning("Could not patch pykakasi data_path: %s", _pk_exc)

        import spotdl
        import yt_dlp
        import mutagen

        _patch_spotdl_ffmpeg(ffmpeg_bridge)
        _patch_spotdl_js_runtime(_QJS_BIN)
        _FFMPEG_VERSION = str(ffmpeg_bridge.getVersion())
        desired_creds = ((client_id or "").strip(), (client_secret or "").strip(), bool(use_official_api))
        if not _INITIALIZED or desired_creds != _CURRENT_CREDS:
            _init_spotify_client(client_id, client_secret, use_official_api)

        _INITIALIZED = True
        payload = {
            "ready": True,
            "spotdl_version": getattr(spotdl, "__version__", "4.6.0"),
            "yt_dlp_version": getattr(getattr(yt_dlp, "version", None), "__version__", "unknown"),
            "mutagen_version": getattr(mutagen, "version_string", "unknown"),
            "python_version": f"{sys.version_info.major}.{sys.version_info.minor}.{sys.version_info.micro}",
            "ffmpeg_version": _FFMPEG_VERSION,
            "ffmpeg_ok": _FFMPEG_VERSION.lower().startswith("ffmpeg version"),
            "spotify_mode": _SPOTIFY_MODE,
        }
        return json.dumps(payload, ensure_ascii=False)


def reconfigure_spotify(
    client_id: str = "",
    client_secret: str = "",
    use_official_api: bool = False,
) -> str:
    with _INIT_LOCK:
        ok, mode = _init_spotify_client(client_id, client_secret, use_official_api)
        return json.dumps({"ok": ok, "spotify_mode": mode}, ensure_ascii=False)


def _extract_spotify_url(raw: str) -> Optional[str]:
    text = (raw or "").strip()
    if not text:
        return None
    uri_match = _SPOTIFY_URI_RE.search(text)
    if uri_match:
        kind, item_id = uri_match.group(1), uri_match.group(2)
        return f"https://open.spotify.com/{kind}/{item_id}"

    match = _SPOTIFY_URL_RE.search(text)
    if not match:
        return None
    url = match.group(0).rstrip(".,;)!\"'")
    parsed = urlparse(url)
    if parsed.netloc in ("spotify.link", "spoti.fi"):
        try:
            resp = requests.get(url, headers=_BROWSER_HEADERS, allow_redirects=True, timeout=12)
            if "open.spotify.com" in resp.url:
                url = resp.url
        except Exception:
            pass
    # Normalize regional /intl-es/ URLs cleanly
    url = re.sub(r"/intl-[a-zA-Z-]+/", "/", url)
    return url.split("?")[0]


def _extract_youtube_url(raw: str) -> Optional[str]:
    match = _YOUTUBE_URL_RE.search((raw or "").strip())
    return match.group(0).rstrip(".,;)!\"'") if match else None


def _song_to_dict(song: Any) -> Dict[str, Any]:
    artists = list(getattr(song, "artists", None) or [])
    primary_artist = getattr(song, "artist", None) or (artists[0] if artists else "Artista desconocido")
    if not artists:
        artists = [primary_artist]
    return {
        "song_id": str(getattr(song, "song_id", "") or ""),
        "name": str(getattr(song, "name", "") or "Sin título"),
        "artist": str(primary_artist),
        "artists": [str(a) for a in artists],
        "album_name": str(getattr(song, "album_name", "") or ""),
        "album_artist": str(getattr(song, "album_artist", "") or primary_artist),
        "album_id": str(getattr(song, "album_id", None) or getattr(song, "song_id", "") or "trackly_album"),
        "artist_id": str(getattr(song, "artist_id", None) or ""),
        "duration": int(getattr(song, "duration", 0) or 0),
        "year": int(getattr(song, "year", 0) or 0),
        "date": str(getattr(song, "date", "") or ""),
        "track_number": int(getattr(song, "track_number", 1) or 1),
        "tracks_count": int(getattr(song, "tracks_count", 1) or 1),
        "disc_number": int(getattr(song, "disc_number", 1) or 1),
        "disc_count": int(getattr(song, "disc_count", 1) or 1),
        "explicit": bool(getattr(song, "explicit", False)),
        "url": str(getattr(song, "url", "") or ""),
        "cover_url": getattr(song, "cover_url", None),
        "isrc": getattr(song, "isrc", None),
        "publisher": str(getattr(song, "publisher", "") or ""),
        "genres": list(getattr(song, "genres", None) or []),
        "copyright_text": getattr(song, "copyright_text", None),
        "download_url": getattr(song, "download_url", None),
        "list_name": getattr(song, "list_name", None),
        "list_url": getattr(song, "list_url", None),
        "list_position": getattr(song, "list_position", None),
        "list_length": getattr(song, "list_length", None),
    }


def _dict_to_song(data: Dict[str, Any]) -> Any:
    from spotdl.types.song import Song

    artists = data.get("artists") or [data.get("artist") or "Artista desconocido"]
    primary_artist = data.get("artist") or artists[0]
    year_val = int(data.get("year") or 0)
    date_val = str(data.get("date") or (str(year_val) if year_val else ""))
    song_id = str(data.get("song_id") or "")
    url = str(data.get("url") or (f"https://open.spotify.com/track/{song_id}" if song_id else ""))

    return Song(
        name=str(data.get("name") or "Sin título"),
        artists=[str(a) for a in artists],
        artist=str(primary_artist),
        genres=[str(g) for g in (data.get("genres") or [])],
        disc_number=int(data.get("disc_number") or 1),
        disc_count=int(data.get("disc_count") or 1),
        album_name=str(data.get("album_name") or data.get("name") or ""),
        album_artist=str(data.get("album_artist") or primary_artist),
        duration=int(data.get("duration") or 0),
        year=year_val,
        date=date_val,
        track_number=int(data.get("track_number") or 1),
        tracks_count=int(data.get("tracks_count") or 1),
        song_id=song_id or "trackly",
        explicit=bool(data.get("explicit", False)),
        publisher=str(data.get("publisher") or ""),
        url=url,
        isrc=str(data.get("isrc") or ""),
        cover_url=data.get("cover_url"),
        copyright_text=data.get("copyright_text"),
        download_url=data.get("download_url"),
        album_id=str(data.get("album_id") or song_id or "trackly_album"),
        artist_id=str(data.get("artist_id") or "") or None,
        list_name=data.get("list_name"),
        list_url=data.get("list_url"),
        list_position=data.get("list_position"),
        list_length=data.get("list_length"),
    )


def _best_image_url(images: Any) -> Optional[str]:
    if not images or not isinstance(images, list):
        return None
    best = None
    best_area = -1
    for img in images:
        if not isinstance(img, dict):
            continue
        url = img.get("url")
        if not url:
            continue
        w = int(img.get("maxWidth") or img.get("width") or 0)
        h = int(img.get("maxHeight") or img.get("height") or w)
        area = w * h
        if area >= best_area:
            best_area = area
            best = url
    return best


def _resolve_spotify_embed(url: str) -> Optional[Dict[str, Any]]:
    """
    Resilient zero-auth fallback that parses Spotify's public embed page
    (__NEXT_DATA__) for tracks, albums, playlists, and artists.
    """
    match = _SPOTIFY_PATH_RE.search(url)
    if not match:
        return None
    kind, item_id = match.group(1), match.group(2)
    embed_url = f"https://open.spotify.com/embed/{kind}/{item_id}"

    try:
        resp = requests.get(embed_url, headers=_BROWSER_HEADERS, timeout=15)
        if resp.status_code != 200:
            return _resolve_spotify_oembed(url, kind, item_id)
        m = _NEXT_DATA_RE.search(resp.text)
        if not m:
            return _resolve_spotify_oembed(url, kind, item_id)
        next_data = json.loads(m.group(1))
        entity = (
            next_data.get("props", {})
            .get("pageProps", {})
            .get("state", {})
            .get("data", {})
            .get("entity", {})
        )
        if not entity:
            return _resolve_spotify_oembed(url, kind, item_id)

        visual_cover = _best_image_url(
            entity.get("visualIdentity", {}).get("image")
            or entity.get("coverArt", {}).get("sources")
        )
        title = entity.get("name") or entity.get("title") or "Spotify"
        subtitle = entity.get("subtitle") or ""
        release_iso = (entity.get("releaseDate") or {}).get("isoString") or ""
        release_year = int(release_iso[:4]) if len(release_iso) >= 4 and release_iso[:4].isdigit() else 0

        if kind == "track":
            raw_artists = entity.get("artists") or []
            artist_names = [a.get("name") for a in raw_artists if isinstance(a, dict) and a.get("name")]
            if not artist_names and subtitle:
                artist_names = [p.strip() for p in subtitle.split(",") if p.strip()]
            if not artist_names:
                artist_names = ["Artista desconocido"]
            duration_sec = int(int(entity.get("duration") or 0) / 1000)
            track_dict = {
                "song_id": item_id,
                "name": title,
                "artist": artist_names[0],
                "artists": artist_names,
                "album_name": title,
                "album_artist": artist_names[0],
                "duration": duration_sec,
                "year": release_year,
                "date": release_iso[:10] if release_iso else "",
                "track_number": 1,
                "tracks_count": 1,
                "disc_number": 1,
                "disc_count": 1,
                "explicit": bool(entity.get("isExplicit", False)),
                "url": f"https://open.spotify.com/track/{item_id}",
                "cover_url": visual_cover,
                "isrc": None,
                "publisher": "",
                "genres": [],
                "copyright_text": None,
                "download_url": None,
            }
            return {
                "kind": "track",
                "source": "spotify_embed",
                "collection": None,
                "tracks": [track_dict],
            }

        # Album / Playlist / Artist track list
        raw_tracks = entity.get("trackList") or []
        tracks: List[Dict[str, Any]] = []
        total = len(raw_tracks)
        for idx, t in enumerate(raw_tracks, 1):
            t_uri = str(t.get("uri") or "")
            t_id = t_uri.split(":")[-1] if ":" in t_uri else f"{item_id}_{idx}"
            t_title = t.get("title") or "Sin título"
            t_sub = t.get("subtitle") or subtitle or "Artista desconocido"
            t_artists = [a.strip() for a in re.split(r",\s*|\u00a0", t_sub) if a.strip()] or ["Artista desconocido"]
            t_dur = int(int(t.get("duration") or 0) / 1000)
            tracks.append(
                {
                    "song_id": t_id,
                    "name": t_title,
                    "artist": t_artists[0],
                    "artists": t_artists,
                    "album_name": title if kind == "album" else (t.get("album") or title),
                    "album_artist": subtitle if kind == "album" else t_artists[0],
                    "duration": t_dur,
                    "year": release_year,
                    "date": release_iso[:10] if release_iso else "",
                    "track_number": idx,
                    "tracks_count": total,
                    "disc_number": 1,
                    "disc_count": 1,
                    "explicit": bool(t.get("isExplicit", False)),
                    "url": f"https://open.spotify.com/track/{t_id}" if t_id else url,
                    "cover_url": visual_cover,
                    "isrc": None,
                    "publisher": "",
                    "genres": [],
                    "copyright_text": None,
                    "download_url": None,
                    "list_name": title,
                    "list_url": url,
                    "list_position": idx,
                    "list_length": total,
                }
            )

        if not tracks:
            return _resolve_spotify_oembed(url, kind, item_id)

        is_truncated = kind == "playlist" and len(tracks) >= 100
        note = (
            _t(
                "Los enlaces públicos de Spotify muestran hasta 100 canciones. "
                "Para playlists más grandes, configura tu Spotify API en Ajustes.",
                "Public Spotify links show up to 100 tracks. "
                "For larger playlists, configure your Spotify API credentials in Settings.",
            )
            if is_truncated
            else None
        )

        return {
            "kind": kind,
            "source": "spotify_embed",
            "collection": {
                "id": item_id,
                "type": kind,
                "title": title,
                "subtitle": subtitle or _songs_label(len(tracks)),
                "cover_url": visual_cover,
                "source_url": url,
                "track_count": len(tracks),
                "year": str(release_year) if release_year else "",
                "is_truncated": is_truncated,
                "note": note,
            },
            "collections": [],
            "tracks": tracks,
        }
    except Exception as exc:
        logger.warning("Spotify embed fallback failed: %s", exc)
        return _resolve_spotify_oembed(url, kind, item_id)


def _resolve_spotify_oembed(url: str, kind: str, item_id: str) -> Optional[Dict[str, Any]]:
    try:
        resp = requests.get(
            "https://open.spotify.com/oembed",
            params={"url": url},
            headers=_BROWSER_HEADERS,
            timeout=10,
        )
        if resp.status_code != 200:
            return None
        data = resp.json()
        title = data.get("title") or "Spotify Track"
        cover = data.get("thumbnail_url")
        if kind == "track":
            return {
                "kind": "track",
                "source": "spotify_oembed",
                "collection": None,
                "tracks": [
                    {
                        "song_id": item_id,
                        "name": title,
                        "artist": "Spotify",
                        "artists": ["Spotify"],
                        "album_name": title,
                        "album_artist": "Spotify",
                        "duration": 0,
                        "year": 0,
                        "date": "",
                        "track_number": 1,
                        "tracks_count": 1,
                        "disc_number": 1,
                        "disc_count": 1,
                        "explicit": False,
                        "url": url,
                        "cover_url": cover,
                        "isrc": None,
                        "publisher": "",
                        "genres": [],
                        "copyright_text": None,
                        "download_url": None,
                    }
                ],
            }
    except Exception:
        pass
    return None


def _search_ytmusic(query: str, limit: int = 15) -> List[Dict[str, Any]]:
    from ytmusicapi import YTMusic

    ytm = YTMusic()
    raw_results = ytm.search(query, filter="songs", limit=limit) or []
    tracks: List[Dict[str, Any]] = []
    for idx, item in enumerate(raw_results[:limit], 1):
        video_id = item.get("videoId")
        if not video_id:
            continue
        title = item.get("title") or "Sin título"
        raw_artists = item.get("artists") or []
        artists = [a.get("name") for a in raw_artists if isinstance(a, dict) and a.get("name")]
        if not artists:
            artists = ["Artista desconocido"]
        album_obj = item.get("album")
        album_name = album_obj.get("name") if isinstance(album_obj, dict) and album_obj.get("name") else title
        duration = int(item.get("duration_seconds") or 0)
        thumbs = item.get("thumbnails") or []
        cover_url = None
        if thumbs:
            cover_url = thumbs[-1].get("url")
            # Upgrade standard lh3 thumbnail resolution for crisp Material 3 cards
            if cover_url and "=w" in cover_url:
                cover_url = re.sub(r"=w\d+-h\d+", "=w544-h544", cover_url)
        year_str = str(item.get("year") or "")
        year = int(year_str) if year_str.isdigit() else 0
        yt_url = f"https://music.youtube.com/watch?v={video_id}"
        tracks.append(
            {
                "song_id": video_id,
                "name": title,
                "artist": artists[0],
                "artists": artists,
                "album_name": album_name,
                "album_artist": artists[0],
                "duration": duration,
                "year": year,
                "date": year_str,
                "track_number": idx,
                "tracks_count": len(raw_results),
                "disc_number": 1,
                "disc_count": 1,
                "explicit": bool(item.get("isExplicit", False)),
                "url": yt_url,
                "cover_url": cover_url,
                "isrc": None,
                "publisher": "",
                "genres": [],
                "copyright_text": None,
                "download_url": yt_url,
            }
        )
    return tracks


def _resolve_youtube_url(url: str) -> Dict[str, Any]:
    from yt_dlp import YoutubeDL

    opts = {
        "quiet": True,
        "no_warnings": True,
        "extract_flat": "in_playlist",
        "skip_download": True,
        "extractor_args": {"youtube": {"player_client": ["android_vr", "android", "tv"]}},
    }
    with YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=False)
    if not info:
        raise RuntimeError(
            _t(
                "No se pudo obtener información del enlace de YouTube.",
                "Could not fetch information for this YouTube link.",
            )
        )

    entries = info.get("entries")
    if entries:
        tracks = []
        entry_list = [e for e in entries if e][:100]
        pl_title = info.get("title") or _t("Playlist de YouTube", "YouTube Playlist")
        pl_cover = info.get("thumbnail")
        for idx, e in enumerate(entry_list, 1):
            vid = e.get("id") or ""
            watch_url = e.get("url") or (f"https://music.youtube.com/watch?v={vid}" if vid else url)
            if not watch_url.startswith("http"):
                watch_url = f"https://music.youtube.com/watch?v={watch_url}"
            artist = e.get("uploader") or e.get("channel") or "YouTube"
            thumbs = e.get("thumbnails") or []
            cover = (thumbs[-1].get("url") if thumbs else None) or pl_cover
            tracks.append(
                {
                    "song_id": vid or f"yt_{idx}",
                    "name": e.get("title") or _t("Sin título", "Untitled"),
                    "artist": artist,
                    "artists": [artist],
                    "album_name": pl_title,
                    "album_artist": artist,
                    "duration": int(e.get("duration") or 0),
                    "year": 0,
                    "date": "",
                    "track_number": idx,
                    "tracks_count": len(entry_list),
                    "disc_number": 1,
                    "disc_count": 1,
                    "explicit": False,
                    "url": watch_url,
                    "cover_url": cover,
                    "isrc": None,
                    "publisher": "",
                    "genres": [],
                    "copyright_text": None,
                    "download_url": watch_url,
                    "list_name": pl_title,
                    "list_url": url,
                    "list_position": idx,
                    "list_length": len(entry_list),
                }
            )
        return {
            "kind": "playlist",
            "source": "youtube",
            "collection": {
                "type": "playlist",
                "title": pl_title,
                "subtitle": f"{_songs_label(len(tracks))} • YouTube",
                "cover_url": pl_cover,
                "source_url": url,
                "track_count": len(tracks),
            },
            "tracks": tracks,
        }

    vid = info.get("id") or "yt_track"
    artist = info.get("artist") or info.get("uploader") or info.get("channel") or "YouTube"
    album = info.get("album") or info.get("title") or ""
    year_str = str(info.get("release_year") or (info.get("upload_date") or "")[:4])
    year = int(year_str) if year_str.isdigit() else 0
    return {
        "kind": "track",
        "source": "youtube",
        "collection": None,
        "tracks": [
            {
                "song_id": vid,
                "name": info.get("track") or info.get("title") or "Sin título",
                "artist": artist,
                "artists": [artist],
                "album_name": album,
                "album_artist": artist,
                "duration": int(info.get("duration") or 0),
                "year": year,
                "date": year_str,
                "track_number": 1,
                "tracks_count": 1,
                "disc_number": 1,
                "disc_count": 1,
                "explicit": False,
                "url": info.get("webpage_url") or url,
                "cover_url": info.get("thumbnail"),
                "isrc": None,
                "publisher": "",
                "genres": [],
                "copyright_text": None,
                "download_url": info.get("webpage_url") or url,
            }
        ],
    }


def _upgrade_thumb(url: Optional[str]) -> Optional[str]:
    if not url:
        return None
    if "=w" in url:
        return re.sub(r"=w\d+-h\d+", "=w544-h544", url)
    return url


def _search_ytmusic_albums(query: str, limit: int = 12) -> List[Dict[str, Any]]:
    from ytmusicapi import YTMusic

    ytm = YTMusic()
    raw_results = ytm.search(query, filter="albums", limit=limit) or []
    collections: List[Dict[str, Any]] = []
    seen: set[str] = set()
    for item in raw_results:
        browse_id = item.get("browseId")
        if not browse_id or browse_id in seen:
            continue
        seen.add(browse_id)
        title = item.get("title") or _t("Álbum", "Album")
        raw_artists = item.get("artists") or []
        artists = [a.get("name") for a in raw_artists if isinstance(a, dict) and a.get("name")]
        artist_str = ", ".join(artists) if artists else _t("Artista", "Artist")
        year = str(item.get("year") or "")
        album_type = item.get("type") or _t("Álbum", "Album")
        thumbs = item.get("thumbnails") or []
        cover = _upgrade_thumb(thumbs[-1].get("url")) if thumbs else None
        sub_parts = [p for p in [artist_str, year, album_type] if p]
        collections.append(
            {
                "id": browse_id,
                "type": "album",
                "title": title,
                "subtitle": " • ".join(sub_parts),
                "cover_url": cover,
                "source_url": f"https://music.youtube.com/browse/{browse_id}",
                "track_count": 0,
                "year": year,
                "is_truncated": False,
                "note": None,
            }
        )
        if len(collections) >= limit:
            break
    return collections


def _search_ytmusic_playlists(query: str, limit: int = 12) -> List[Dict[str, Any]]:
    from ytmusicapi import YTMusic

    ytm = YTMusic()
    combined: List[Dict[str, Any]] = []
    for flt in ("community_playlists", "featured_playlists"):
        try:
            combined.extend(ytm.search(query, filter=flt, limit=limit) or [])
        except Exception:
            pass
    if not combined:
        try:
            combined = ytm.search(query, filter="playlists", limit=limit) or []
        except Exception:
            combined = []

    collections: List[Dict[str, Any]] = []
    seen: set[str] = set()
    for item in combined:
        browse_id = item.get("browseId") or ""
        if not browse_id:
            continue
        pl_id = browse_id[2:] if browse_id.startswith("VL") else browse_id
        if pl_id in seen:
            continue
        seen.add(pl_id)
        title = item.get("title") or "Playlist"
        author = item.get("author") or ""
        if isinstance(author, list):
            author = ", ".join(a.get("name", "") for a in author if isinstance(a, dict) and a.get("name"))
        item_count_raw = str(item.get("itemCount") or "")
        count_digits = re.sub(r"[^0-9]", "", item_count_raw)
        track_count = int(count_digits) if count_digits.isdigit() else 0
        thumbs = item.get("thumbnails") or []
        cover = _upgrade_thumb(thumbs[-1].get("url")) if thumbs else None
        sub_parts = []
        if author:
            sub_parts.append(str(author))
        if track_count > 0:
            sub_parts.append(_songs_label(track_count))
        collections.append(
            {
                "id": pl_id,
                "type": "playlist",
                "title": title,
                "subtitle": " • ".join(sub_parts) or "Playlist",
                "cover_url": cover,
                "source_url": f"https://music.youtube.com/playlist?list={pl_id}",
                "track_count": track_count,
                "year": "",
                "is_truncated": False,
                "note": None,
            }
        )
        if len(collections) >= limit:
            break
    return collections


def _search_spotify_official_collections(query: str, kind: str, limit: int = 12) -> List[Dict[str, Any]]:
    from spotdl.utils.spotify import SpotifyClient

    client = SpotifyClient()
    sp_type = "album" if kind == "albums" else "playlist"
    res = client.search(q=query, type=sp_type, limit=limit) or {}
    key = "albums" if sp_type == "album" else "playlists"
    items = (res.get(key) or {}).get("items") or []
    collections: List[Dict[str, Any]] = []
    for item in items:
        if not isinstance(item, dict):
            continue
        cid = item.get("id") or ""
        title = item.get("name") or sp_type.capitalize()
        cover = _best_image_url(item.get("images"))
        sp_url = (item.get("external_urls") or {}).get("spotify") or f"https://open.spotify.com/{sp_type}/{cid}"
        if sp_type == "album":
            artists = [a.get("name") for a in (item.get("artists") or []) if isinstance(a, dict) and a.get("name")]
            year = str(item.get("release_date") or "")[:4]
            total = int(item.get("total_tracks") or 0)
            sub_parts = [p for p in [", ".join(artists), year, _songs_label(total) if total else ""] if p]
            collections.append(
                {
                    "id": cid,
                    "type": "album",
                    "title": title,
                    "subtitle": " • ".join(sub_parts),
                    "cover_url": cover,
                    "source_url": sp_url,
                    "track_count": total,
                    "year": year,
                    "is_truncated": False,
                    "note": None,
                }
            )
        else:
            owner = (item.get("owner") or {}).get("display_name") or "Spotify"
            total = int((item.get("tracks") or {}).get("total") or 0)
            sub = f"{owner} • {_songs_label(total)}" if total else owner
            collections.append(
                {
                    "id": cid,
                    "type": "playlist",
                    "title": title,
                    "subtitle": sub,
                    "cover_url": cover,
                    "source_url": sp_url,
                    "track_count": total,
                    "year": "",
                    "is_truncated": False,
                    "note": None,
                }
            )
    return collections


def resolve_collection(collection_type: str, collection_id_or_url: str) -> str:
    """Resolve all tracks of an album or playlist (Spotify URL or YTMusic browseId/playlistId)."""
    raw = (collection_id_or_url or "").strip()
    if not raw:
        raise RuntimeError(_t("Identificador de colección vacío", "Empty collection identifier"))

    if "open.spotify.com" in raw or "spotify:" in raw or "spotify.link" in raw:
        return resolve_query(raw, limit=250, search_mode="songs")

    from ytmusicapi import YTMusic

    ytm = YTMusic()
    kind = (collection_type or "album").lower()

    if kind == "album":
        data = ytm.get_album(raw)
        if not data:
            raise RuntimeError(_t("No se encontró el álbum seleccionado.", "Selected album was not found."))
        album_title = data.get("title") or _t("Álbum", "Album")
        raw_album_artists = data.get("artists") or []
        album_artists = [a.get("name") for a in raw_album_artists if isinstance(a, dict) and a.get("name")]
        album_artist = album_artists[0] if album_artists else _t("Artista", "Artist")
        year_str = str(data.get("year") or "")
        year = int(year_str) if year_str.isdigit() else 0
        thumbs = data.get("thumbnails") or []
        album_cover = _upgrade_thumb(thumbs[-1].get("url")) if thumbs else None
        raw_tracks = data.get("tracks") or []
        total = len(raw_tracks)
        source_url = f"https://music.youtube.com/browse/{raw}"

        tracks: List[Dict[str, Any]] = []
        for idx, t in enumerate(raw_tracks, 1):
            vid = t.get("videoId")
            if not vid:
                continue
            t_artists = [
                a.get("name") for a in (t.get("artists") or [])
                if isinstance(a, dict) and a.get("name")
            ] or album_artists or [album_artist]
            yt_url = f"https://music.youtube.com/watch?v={vid}"
            tracks.append(
                {
                    "song_id": vid,
                    "name": t.get("title") or f"Pista {idx}",
                    "artist": t_artists[0],
                    "artists": t_artists,
                    "album_name": album_title,
                    "album_artist": album_artist,
                    "album_id": raw,
                    "artist_id": "",
                    "duration": int(t.get("duration_seconds") or 0),
                    "year": year,
                    "date": year_str,
                    "track_number": int(t.get("trackNumber") or idx),
                    "tracks_count": total,
                    "disc_number": 1,
                    "disc_count": 1,
                    "explicit": bool(t.get("isExplicit", False)),
                    "url": yt_url,
                    "cover_url": album_cover,
                    "isrc": "",
                    "publisher": "",
                    "genres": [],
                    "copyright_text": None,
                    "download_url": yt_url,
                    "list_name": album_title,
                    "list_url": source_url,
                    "list_position": idx,
                    "list_length": total,
                }
            )

        sub_parts = [
            p
            for p in [", ".join(album_artists) if album_artists else album_artist, year_str, _songs_label(len(tracks))]
            if p
        ]
        return json.dumps(
            {
                "kind": "album",
                "source": "ytmusic",
                "collection": {
                    "id": raw,
                    "type": "album",
                    "title": album_title,
                    "subtitle": " • ".join(sub_parts),
                    "cover_url": album_cover,
                    "source_url": source_url,
                    "track_count": len(tracks),
                    "year": year_str,
                    "is_truncated": False,
                    "note": None,
                },
                "collections": [],
                "tracks": tracks,
            },
            ensure_ascii=False,
        )

    # Playlist
    pl_id = raw[2:] if raw.startswith("VL") else raw
    data = ytm.get_playlist(pl_id, limit=250)
    if not data:
        raise RuntimeError(_t("No se encontró la playlist seleccionada.", "Selected playlist was not found."))
    pl_title = data.get("title") or "Playlist"
    author_obj = data.get("author")
    author = author_obj.get("name") if isinstance(author_obj, dict) else str(author_obj or "")
    thumbs = data.get("thumbnails") or []
    pl_cover = _upgrade_thumb(thumbs[-1].get("url")) if thumbs else None
    raw_tracks = [t for t in (data.get("tracks") or []) if isinstance(t, dict) and t.get("videoId")]
    total = len(raw_tracks)
    source_url = f"https://music.youtube.com/playlist?list={pl_id}"

    tracks = []
    for idx, t in enumerate(raw_tracks, 1):
        vid = t.get("videoId")
        t_artists = [
            a.get("name") for a in (t.get("artists") or [])
            if isinstance(a, dict) and a.get("name")
        ] or [_t("Artista desconocido", "Unknown artist")]
        alb_obj = t.get("album")
        alb_name = alb_obj.get("name") if isinstance(alb_obj, dict) and alb_obj.get("name") else pl_title
        t_thumbs = t.get("thumbnails") or []
        t_cover = _upgrade_thumb(t_thumbs[-1].get("url")) if t_thumbs else pl_cover
        yt_url = f"https://music.youtube.com/watch?v={vid}"
        tracks.append(
            {
                "song_id": vid,
                "name": t.get("title") or _t(f"Pista {idx}", f"Track {idx}"),
                "artist": t_artists[0],
                "artists": t_artists,
                "album_name": alb_name,
                "album_artist": t_artists[0],
                "album_id": pl_id,
                "artist_id": "",
                "duration": int(t.get("duration_seconds") or 0),
                "year": 0,
                "date": "",
                "track_number": idx,
                "tracks_count": total,
                "disc_number": 1,
                "disc_count": 1,
                "explicit": bool(t.get("isExplicit", False)),
                "url": yt_url,
                "cover_url": t_cover,
                "isrc": "",
                "publisher": "",
                "genres": [],
                "copyright_text": None,
                "download_url": yt_url,
                "list_name": pl_title,
                "list_url": source_url,
                "list_position": idx,
                "list_length": total,
            }
        )

    sub = f"{author} • {_songs_label(len(tracks))}" if author else _songs_label(len(tracks))
    return json.dumps(
        {
            "kind": "playlist",
            "source": "ytmusic",
            "collection": {
                "id": pl_id,
                "type": "playlist",
                "title": pl_title,
                "subtitle": sub,
                "cover_url": pl_cover,
                "source_url": source_url,
                "track_count": len(tracks),
                "year": "",
                "is_truncated": False,
                "note": None,
            },
            "collections": [],
            "tracks": tracks,
        },
        ensure_ascii=False,
    )


def resolve_query(query: str, limit: int = 15, search_mode: str = "songs") -> str:
    """Resolve a Spotify URL, YouTube URL, shared text, or search term (songs/albums/playlists)."""
    raw = (query or "").strip()
    if not raw:
        return json.dumps({"kind": "search", "source": "none", "collection": None, "collections": [], "tracks": []})

    spotify_url = _extract_spotify_url(raw)
    if spotify_url:
        match = _SPOTIFY_PATH_RE.search(spotify_url)
        kind = match.group(1) if match else "track"
        item_id = match.group(2) if match else ""

        # 1. If the user configured Official Spotify API credentials, use spotDL's official Spotipy path first
        if _SPOTIFY_READY and _SPOTIFY_MODE == "official":
            try:
                from spotdl.utils.search import parse_query

                songs = parse_query([spotify_url])
                if songs:
                    tracks = [_song_to_dict(s) for s in songs]
                    collection = None
                    if kind in ("album", "playlist", "artist"):
                        first = tracks[0]
                        col_title = first.get("list_name") or first.get("album_name") or kind.capitalize()
                        col_sub = (
                            f"{first.get('album_artist', first.get('artist', ''))} • {_songs_label(len(tracks))}"
                            if kind == "album"
                            else _songs_label(len(tracks))
                        )
                        collection = {
                            "id": item_id,
                            "type": kind,
                            "title": col_title,
                            "subtitle": col_sub,
                            "cover_url": first.get("cover_url"),
                            "source_url": spotify_url,
                            "track_count": len(tracks),
                            "year": str(first.get("year") or "") if first.get("year") else "",
                            "is_truncated": False,
                            "note": None,
                        }
                    return json.dumps(
                        {
                            "kind": kind,
                            "source": f"spotdl_{_SPOTIFY_MODE}",
                            "collection": collection,
                            "collections": [],
                            "tracks": tracks,
                        },
                        ensure_ascii=False,
                    )
            except Exception as exc:
                logger.warning("Official spotDL parse_query failed for %s: %s", spotify_url, exc)

        # 2. Fast zero-auth Spotify Embed resolver (<500ms for tracks, albums, playlists & artists)
        embed_res = _resolve_spotify_embed(spotify_url)
        if embed_res and embed_res.get("tracks"):
            return json.dumps(embed_res, ensure_ascii=False)

        # 3. Last-resort fallback to SpotipyFree if embed returned nothing
        if _SPOTIFY_READY and _SPOTIFY_MODE != "official":
            try:
                from spotdl.utils.search import parse_query

                songs = parse_query([spotify_url])
                if songs:
                    tracks = [_song_to_dict(s) for s in songs]
                    return json.dumps(
                        {
                            "kind": kind,
                            "source": f"spotdl_{_SPOTIFY_MODE}",
                            "collection": None,
                            "collections": [],
                            "tracks": tracks,
                        },
                        ensure_ascii=False,
                    )
            except Exception as exc:
                logger.warning("SpotipyFree fallback failed for %s: %s", spotify_url, exc)

        raise RuntimeError(
            _t(
                "No se pudo resolver el enlace de Spotify. Verifica tu conexión o configura credenciales de Spotify API en Ajustes.",
                "Could not resolve this Spotify link. Check your connection or configure Spotify API credentials in Settings.",
            )
        )

    youtube_url = _extract_youtube_url(raw)
    if youtube_url:
        res = _resolve_youtube_url(youtube_url)
        res.setdefault("collections", [])
        return json.dumps(res, ensure_ascii=False)

    mode = (search_mode or "songs").lower()

    # 3. Album / Playlist text search
    if mode in ("albums", "playlists"):
        if _SPOTIFY_READY and _SPOTIFY_MODE == "official":
            try:
                sp_cols = _search_spotify_official_collections(raw, mode, limit=limit)
                if sp_cols:
                    return json.dumps(
                        {
                            "kind": f"search_{mode}",
                            "source": f"spotdl_{_SPOTIFY_MODE}",
                            "collection": None,
                            "collections": sp_cols,
                            "tracks": [],
                        },
                        ensure_ascii=False,
                    )
            except Exception as exc:
                logger.warning("Official Spotify %s search fell back to YTMusic: %s", mode, exc)

        ytm_cols = (
            _search_ytmusic_albums(raw, limit=limit)
            if mode == "albums"
            else _search_ytmusic_playlists(raw, limit=limit)
        )
        return json.dumps(
            {
                "kind": f"search_{mode}",
                "source": "ytmusic",
                "collection": None,
                "collections": ytm_cols,
                "tracks": [],
            },
            ensure_ascii=False,
        )

    # 4. Song text search: use Official Spotify API if configured, otherwise instant YouTube Music search
    if _SPOTIFY_READY and _SPOTIFY_MODE == "official":
        try:
            from spotdl.utils.search import get_search_results

            songs = get_search_results(raw)
            if songs:
                tracks = [_song_to_dict(s) for s in songs[:limit]]
                return json.dumps(
                    {
                        "kind": "search",
                        "source": f"spotdl_{_SPOTIFY_MODE}",
                        "collection": None,
                        "collections": [],
                        "tracks": tracks,
                    },
                    ensure_ascii=False,
                )
        except Exception as exc:
            logger.warning("spotDL official text search fell back to YTMusic: %s", exc)

    ytm_tracks = _search_ytmusic(raw, limit=limit)
    return json.dumps(
        {
            "kind": "search",
            "source": "ytmusic",
            "collection": None,
            "collections": [],
            "tracks": ytm_tracks,
        },
        ensure_ascii=False,
    )


def _translate_stage(message: str, percent: int) -> Tuple[str, str]:
    low = (message or "").lower()
    if "search" in low or "found" in low:
        return "searching", _t("Buscando mejor fuente de audio…", "Finding best audio source…")
    if "download" in low:
        return "downloading", _t("Descargando flujo de audio…", "Downloading audio stream…")
    if "convert" in low or "ffmpeg" in low:
        return "converting", _t("Convirtiendo con FFmpeg…", "Converting with FFmpeg…")
    if "metadata" in low or "embed" in low or "lyric" in low:
        return "tagging", _t("Incrustando carátula, metadatos y letras…", "Embedding artwork, tags & lyrics…")
    if "done" in low or "complete" in low or percent >= 100:
        return "exporting", _t("Finalizando archivo…", "Finalizing file…")
    if percent < 15:
        return "searching", _t("Preparando descarga con spotDL…", "Preparing spotDL download…")
    if percent < 75:
        return "downloading", _t("Descargando audio…", "Downloading audio…")
    return "converting", _t("Procesando audio y etiquetas…", "Processing audio & metadata…")


def download_track(
    track_json: str,
    settings_json: str,
    staging_dir: str,
    progress_callback: Any = None,
    cancel_checker: Any = None,
) -> str:
    """
    Download, convert, tag, and optionally generate .lrc lyrics for one track
    using spotDL's Downloader + bundled native FFmpeg.
    """
    from spotdl.download.downloader import Downloader
    from spotdl.utils.ffmpeg import FFMPEG_FORMATS

    track_data = json.loads(track_json)
    cfg = json.loads(settings_json)
    os.makedirs(staging_dir, exist_ok=True)

    song = _dict_to_song(track_data)

    def _check_cancelled() -> None:
        if cancel_checker is not None:
            try:
                if bool(cancel_checker.isCancelled()):
                    raise CancelledDownloadError("Descarga cancelada por el usuario")
            except CancelledDownloadError:
                raise
            except Exception:
                pass

    last_percent = -1

    def _emit(percent: int, stage: str, msg: str) -> None:
        nonlocal last_percent
        clamped = max(0, min(100, int(percent)))
        if clamped == last_percent and stage == "downloading":
            return
        last_percent = clamped
        if progress_callback is not None:
            try:
                progress_callback.onProgress(clamped, stage, msg)
            except Exception:
                pass

    _check_cancelled()
    _emit(3, "searching", _t("Iniciando motor spotDL…", "Starting spotDL engine…"))

    fmt = str(cfg.get("format") or "mp3").lower()
    if fmt not in FFMPEG_FORMATS:
        fmt = "mp3"

    bitrate = cfg.get("bitrate") or "auto"
    if bitrate == "auto" or bitrate == "":
        bitrate_opt = "auto"
    elif bitrate == "disable":
        bitrate_opt = "disable"
    else:
        bitrate_opt = str(bitrate)

    audio_providers = cfg.get("audio_providers") or ["youtube-music", "youtube"]
    generate_lrc = bool(cfg.get("generate_lrc", False))
    skip_album_art = bool(cfg.get("skip_album_art", False))
    number_tracks = bool(cfg.get("number_tracks", False))
    collection_type = (cfg.get("collection_type") or "").lower()
    lyrics_providers = ["synced", "musixmatch", "azlyrics"] if generate_lrc else []

    if number_tracks and collection_type == "album":
        filename_pattern = "{track-number} - {title}.{output-ext}"
    elif number_tracks and collection_type in ("playlist", "artist"):
        filename_pattern = "{list-position} - {artists} - {title}.{output-ext}"
    else:
        filename_pattern = "{artists} - {title}.{output-ext}"

    output_template = os.path.join(staging_dir, filename_pattern)

    downloader_settings: Dict[str, Any] = {
        "audio_providers": audio_providers,
        "lyrics_providers": lyrics_providers,
        "output": output_template,
        "format": fmt,
        "bitrate": bitrate_opt,
        "ffmpeg": "ffmpeg",
        "overwrite": "force",
        "generate_lrc": generate_lrc,
        "skip_album_art": skip_album_art,
        "playlist_numbering": bool(number_tracks and collection_type in ("playlist", "artist")),
        "simple_tui": True,
        "threads": 1,
        "preload": False,
        "scan_for_songs": False,
        "print_errors": False,
        "yt_dlp_args": None,
        "log_level": "WARNING",
    }

    loop = asyncio.new_event_loop()
    asyncio.set_event_loop(loop)
    try:
        downloader = Downloader(settings=downloader_settings, loop=loop)

        # Hook spotDL's ProgressHandler callback
        def _on_spotdl_update(song_tracker: Any, message: str) -> None:
            _check_cancelled()
            raw_pct = int(getattr(song_tracker, "progress", 0) or 0)
            # Map spotDL's 0..100 into 5..95 so export step cleanly hits 100%
            mapped = 5 + int(raw_pct * 0.90)
            stage, ui_msg = _translate_stage(str(message or ""), raw_pct)
            _emit(mapped, stage, ui_msg)

        downloader.progress_handler.update_callback = _on_spotdl_update

        # Also hook yt-dlp byte-level progress on every audio provider for smooth wave progress!
        def _ytdlp_hook(d: Dict[str, Any]) -> None:
            _check_cancelled()
            status = d.get("status")
            if status == "downloading":
                total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
                downloaded = d.get("downloaded_bytes") or 0
                if total > 0:
                    ratio = min(1.0, float(downloaded) / float(total))
                    pct = 12 + int(ratio * 58)  # 12% -> 70%
                    speed = d.get("speed")
                    speed_txt = f" • {speed / 1024:.0f} KB/s" if speed else ""
                    _emit(
                        pct,
                        "downloading",
                        _t(
                            f"Descargando audio ({int(ratio * 100)}%){speed_txt}",
                            f"Downloading audio ({int(ratio * 100)}%){speed_txt}",
                        ),
                    )
            elif status == "finished":
                _emit(74, "converting", _t("Convirtiendo audio con FFmpeg…", "Converting audio with FFmpeg…"))

        for provider in getattr(downloader, "audio_providers", []):
            ah = getattr(provider, "audio_handler", None)
            if ah is not None and hasattr(ah, "add_progress_hook"):
                ah.add_progress_hook(_ytdlp_hook)

        _check_cancelled()
        _, output_path = downloader.download_song(song)
        _check_cancelled()

        if output_path is None or not Path(output_path).exists():
            # Fallback scan in staging_dir in case spotDL normalized the filename
            candidates = [
                p for p in Path(staging_dir).iterdir()
                if p.is_file() and p.suffix.lower().lstrip(".") in FFMPEG_FORMATS
            ]
            if candidates:
                output_path = max(candidates, key=lambda p: p.stat().st_mtime)

        if output_path is None or not Path(output_path).exists():
            err_detail = "; ".join(downloader.errors) if getattr(downloader, "errors", None) else ""
            suffix = (": " + err_detail) if err_detail else "."
            raise RuntimeError(
                _t(
                    f"spotDL no pudo completar la descarga{suffix}",
                    f"spotDL could not complete the download{suffix}",
                )
            )

        audio_file = Path(output_path)
        lrc_candidate = audio_file.with_suffix(".lrc")
        lrc_path = str(lrc_candidate) if lrc_candidate.exists() else None
        if lrc_path is None and generate_lrc:
            lrc_files = list(Path(staging_dir).glob("*.lrc"))
            if lrc_files:
                lrc_path = str(lrc_files[0])

        _emit(96, "exporting", _t("Guardando en tu biblioteca de música…", "Saving to your music library…"))
        return json.dumps(
            {
                "audio_path": str(audio_file),
                "lrc_path": lrc_path,
                "file_name": audio_file.name,
                "file_size": audio_file.stat().st_size,
                "format": fmt,
            },
            ensure_ascii=False,
        )
    finally:
        try:
            loop.close()
        except Exception:
            pass
