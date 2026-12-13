const REPO = "k4rmakoma0/trackly";
const RELEASE_API = `https://api.github.com/repos/${REPO}/releases/latest`;

const TRANSLATIONS = {
  es: {
    metaTitle: "Trackly — Descarga música de Spotify con spotDL en Android",
    metaDesc:
      "Trackly es una app Android nativa con spotDL 4.6.0, Python 3.14 y FFmpegKit 16KB embebidos en el APK. Descarga canciones, álbumes completos y playlists con carátula HD, ID3 y letras .lrc bajo Material 3 Expressive.",
    skip: "Saltar al contenido",
    "nav.aria": "Navegación principal",
    "nav.homeAria": "Trackly inicio",
    "nav.features": "Funciones",
    "nav.formats": "Formatos",
    "nav.install": "Instalar",
    "nav.faq": "FAQ",
    "nav.themeAria": "Cambiar tema claro u oscuro",
    "nav.downloadAria": "Descargar APK",
    "nav.download": "Descargar",
    "hero.engineBadge": "spotDL 4.6.0 embebido",
    "hero.title": 'Tu música de Spotify, <span class="text-accent">directo en tu Android</span>',
    "hero.subtitle":
      "Descarga canciones, álbumes completos y playlists con carátula HD, etiquetas ID3 y letras sincronizadas <code>.lrc</code> usando <strong>spotDL</strong> corriendo 100% dentro del APK. Sin PC, sin Termux y sin anuncios.",
    "hero.downloadCta": "Descargar APK",
    "hero.sourceCta": "Código fuente",
    "hero.chip16kb": "Páginas 16 KB (Pixel 9/10)",
    "hero.copyBtn": "Copiar",
    "hero.copyAria": "Copiar hash SHA-256",
    "hero.qrTitle": "¿Estás en tu computadora?",
    "hero.qrDesc":
      'Escanea con la cámara de tu Android o abre <a id="qr-download-link" href="download/"><code>trackly.alanxlabs.xyz/download</code></a> para bajar el APK al instante.',
    "showcase.tablistAria": "Capturas reales de Trackly",
    "showcase.tabAlbum": "Álbum",
    "showcase.tabLive": "En vivo",
    "showcase.tabDone": "Lista",
    "showcase.tabSettings": "Ajustes",
    "features.eyebrow": "Arquitectura on-device",
    "features.title": "Todo el poder de spotDL, con la fluidez de Material 3 Expressive",
    "features.subtitle":
      "Diseñada desde cero en Kotlin y Jetpack Compose para sentirse rápida, táctil y autosuficiente en cualquier Android moderno.",
    "features.c1Title": "Motor spotDL 4.6.0 embebido",
    "features.c1Body":
      "Python 3.14, <code>spotdl</code>, <code>yt-dlp</code>, <code>QuickJS</code> y <code>FFmpegKit 16KB</code> incluidos dentro del APK. Cero configuraciones de servidor, cero Termux.",
    "features.c2Title": "Álbumes, playlists y Compartir",
    "features.c2Body":
      "Busca por nombre en <strong>Canciones, Álbumes o Playlists</strong>, o desde Spotify toca <strong>Compartir → Trackly</strong>. Soporta colecciones completas y enlaces cortos <code>spotify.link</code>.",
    "features.c3Title": "Carátula HD, ID3 y letras .lrc",
    "features.c3Body":
      "Incrusta automáticamente portada en alta resolución, artista, álbum, año y número de pista con <code>mutagen</code>, más archivo <code>.lrc</code> sincronizado.",
    "features.c4Title": "Cola real y progreso por lote",
    "features.c4Body":
      "<code>ForegroundService</code> con hasta 3 descargas simultáneas, barra ondulada grupal por álbum o playlist, notificación interactiva, cancelación y reintentos con un toque.",
    "features.c5Title": "Subcarpetas y pistas numeradas",
    "features.c5Body":
      "Organiza cada álbum o playlist en su propia subcarpeta dentro de <code>Music/Trackly</code> (o tu carpeta SAF/SD) con pistas numeradas <code>01</code>, <code>02</code>…",
    "features.c6Title": "Material 3 Expressive + You",
    "features.c6Body":
      "Colores dinámicos desde tu fondo de pantalla, <code>SplitButton</code>, barras onduladas, botones conectados y animaciones con física de resortes.",
    "formats.eyebrow": "Transcodificación nativa con FFmpegKit",
    "formats.title": "Elige el formato exacto para cada ocasión",
    "formats.subtitle":
      "Cambia el formato global en Ajustes o sobreescríbelo al vuelo desde el botón dividido antes de bajar una canción, álbum o playlist.",
    "formats.tablistAria": "Formatos soportados",
    "formats.bitrateLabel": "Bitrate recomendado",
    "formats.tagsLabel": "Metadatos y carátula",
    "install.eyebrow": "Listo en 1 minuto",
    "install.title": "Cómo instalar Trackly en tu Android",
    "install.s1Title": "Descarga el APK",
    "install.s1Before": "Baja",
    "install.s1After":
      'desde el botón superior o desde la página de <a href="https://github.com/k4rmakoma0/trackly/releases" target="_blank" rel="noopener noreferrer">Releases en GitHub</a>.',
    "install.s2Title": "Permite la instalación",
    "install.s2Body":
      "Abre el archivo descargado y autoriza <em>“Instalar apps de fuentes desconocidas”</em> para tu navegador o gestor de archivos.",
    "install.s3Title": "Comparte y descarga",
    "install.s3Body":
      "Abre Spotify, toca <strong>Compartir → Trackly</strong> (o busca canciones, álbumes o playlists directo en la app) y disfruta tu música en <code>Music/Trackly</code>.",
    "faq.eyebrow": "Preguntas frecuentes",
    "faq.title": "Dudas rápidas",
    "faq.q1": "¿Necesito instalar Termux, Python o conectar una computadora?",
    "faq.a1":
      "No. Trackly empaqueta Python 3.14, <code>spotdl 4.6.0</code>, <code>yt-dlp</code>, QuickJS y FFmpegKit directamente dentro del APK. Solo instalas la app y empiezas a descargar.",
    "faq.q2": "¿Necesito crear llaves o credenciales de la API de Spotify?",
    "faq.a2":
      "No es necesario para el uso normal. Trackly funciona automáticamente sin llaves. Si descargas playlists de Spotify con más de 100 canciones, en <strong>Ajustes → API de Spotify</strong> puedes agregar opcionalmente tu propio Client ID y Secret.",
    "faq.q3": "¿Funciona en teléfonos nuevos como Pixel 9/10 con páginas de 16 KB?",
    "faq.a3":
      "Sí. Todos los binarios nativos (Python 3.14 de Chaquopy, FFmpegKit 16KB y QuickJS) están alineados a 16 KB (<code>0x4000</code>) y probados en Android 15/16/17.",
    "faq.q4": "¿Dónde se guardan las canciones, álbumes y letras .lrc?",
    "faq.a4":
      "Por defecto en <code>Music/Trackly</code> mediante MediaStore (con subcarpeta automática por álbum o playlist para que aparezcan ordenados en tu reproductor) y las letras sincronizadas en <code>Download/Trackly</code>. También puedes elegir cualquier carpeta personalizada en Ajustes.",
    "faq.q5": "¿Por qué pesa ~83 MB el APK?",
    "faq.a5":
      "Porque incluye el entorno completo de Python 3.14, spotDL, yt-dlp, FFmpegKit (códecs MP3/FLAC/OPUS/AAC/Vorbis) y QuickJS para las arquitecturas <code>arm64-v8a</code> y <code>x86_64</code>, sin depender de descargas externas ni servidores de terceros.",
    "bottomCta.title": "Lleva tu música sin conexión",
    "bottomCta.subtitle": "Código abierto, sin rastreadores y diseñado con Material 3 Expressive.",
    "bottomCta.download": "Descargar",
    "footer.report": "Reportar problema",
    "footer.note":
      "Trackly es una interfaz independiente de código abierto construida sobre spotDL. No está afiliada ni respaldada por Spotify ni YouTube.",
    "mobileBar.aria": "Descarga rápida",
    "mobileBar.download": "Descargar APK",
    toastCopied: "SHA-256 copiado al portapapeles",
    toastCopyFailed: "No se pudo copiar automáticamente",
  },
  en: {
    metaTitle: "Trackly — Download Spotify music with spotDL on Android",
    metaDesc:
      "Trackly is a native Android app with spotDL 4.6.0, Python 3.14, and FFmpegKit 16KB embedded in the APK. Download tracks, full albums, and playlists with HD artwork, ID3 tags, and synced .lrc lyrics in Material 3 Expressive.",
    skip: "Skip to content",
    "nav.aria": "Main navigation",
    "nav.homeAria": "Trackly home",
    "nav.features": "Features",
    "nav.formats": "Formats",
    "nav.install": "Install",
    "nav.faq": "FAQ",
    "nav.themeAria": "Toggle light or dark theme",
    "nav.downloadAria": "Download APK",
    "nav.download": "Download",
    "hero.engineBadge": "Embedded spotDL 4.6.0",
    "hero.title": 'Your Spotify music, <span class="text-accent">straight to Android</span>',
    "hero.subtitle":
      "Download tracks, full albums, and playlists with HD cover art, ID3 tags, and synced <code>.lrc</code> lyrics powered by <strong>spotDL</strong> running 100% inside the APK. No PC, no Termux, no ads.",
    "hero.downloadCta": "Download APK",
    "hero.sourceCta": "Source code",
    "hero.chip16kb": "16 KB pages (Pixel 9/10)",
    "hero.copyBtn": "Copy",
    "hero.copyAria": "Copy SHA-256 hash",
    "hero.qrTitle": "Browsing on desktop?",
    "hero.qrDesc":
      'Scan with your Android camera or open <a id="qr-download-link" href="download/?lang=en"><code>trackly.alanxlabs.xyz/download</code></a> to grab the APK right away.',
    "showcase.tablistAria": "Real Trackly screenshots",
    "showcase.tabAlbum": "Album",
    "showcase.tabLive": "Live",
    "showcase.tabDone": "Done",
    "showcase.tabSettings": "Settings",
    "features.eyebrow": "On-device architecture",
    "features.title": "All the power of spotDL, wrapped in Material 3 Expressive",
    "features.subtitle":
      "Built from scratch with Kotlin and Jetpack Compose to feel fast, tactile, and self-contained on every modern Android device.",
    "features.c1Title": "Embedded spotDL 4.6.0 engine",
    "features.c1Body":
      "Python 3.14, <code>spotdl</code>, <code>yt-dlp</code>, <code>QuickJS</code>, and <code>FFmpegKit 16KB</code> bundled inside the APK. Zero backend servers, zero Termux setup.",
    "features.c2Title": "Albums, playlists & Share",
    "features.c2Body":
      "Search by name across <strong>Songs, Albums, or Playlists</strong>, or tap <strong>Share → Trackly</strong> right from Spotify. Supports full collections and <code>spotify.link</code> short URLs.",
    "features.c3Title": "HD cover art, ID3 & .lrc lyrics",
    "features.c3Body":
      "Automatically embeds high-resolution cover art, artist, album, release year, and track number via <code>mutagen</code>, plus synced <code>.lrc</code> lyrics.",
    "features.c4Title": "Background queue & batch progress",
    "features.c4Body":
      "<code>ForegroundService</code> with up to 3 concurrent downloads, grouped wavy progress per album or playlist, interactive notification, cancel, and one-tap retries.",
    "features.c5Title": "Subfolders & numbered tracks",
    "features.c5Body":
      "Automatically organizes every album or playlist into its own subfolder inside <code>Music/Trackly</code> (or your custom SAF/SD folder) with numbered tracks <code>01</code>, <code>02</code>…",
    "features.c6Title": "Material 3 Expressive + You",
    "features.c6Body":
      "Dynamic wallpaper theming, <code>SplitButton</code> actions, wavy progress indicators, connected toggle groups, and spring-physics animations.",
    "formats.eyebrow": "Native FFmpegKit transcoding",
    "formats.title": "Pick the exact format for every library",
    "formats.subtitle":
      "Set your default format in Settings or override it on the fly from the split button before downloading any track, album, or playlist.",
    "formats.tablistAria": "Supported formats",
    "formats.bitrateLabel": "Recommended bitrate",
    "formats.tagsLabel": "Metadata & cover art",
    "install.eyebrow": "Ready in 1 minute",
    "install.title": "How to install Trackly on Android",
    "install.s1Title": "Download the APK",
    "install.s1Before": "Download",
    "install.s1After":
      'using the button above or from the <a href="https://github.com/k4rmakoma0/trackly/releases" target="_blank" rel="noopener noreferrer">GitHub Releases</a> page.',
    "install.s2Title": "Allow installation",
    "install.s2Body":
      "Open the downloaded file and allow <em>“Install unknown apps”</em> for your browser or file manager.",
    "install.s3Title": "Share and download",
    "install.s3Body":
      "Open Spotify, tap <strong>Share → Trackly</strong> (or search tracks, albums, or playlists directly in the app), and play your offline music in <code>Music/Trackly</code>.",
    "faq.eyebrow": "Frequently asked questions",
    "faq.title": "Quick answers",
    "faq.q1": "Do I need Termux, Python, or a computer connected?",
    "faq.a1":
      "No. Trackly bundles Python 3.14, <code>spotdl 4.6.0</code>, <code>yt-dlp</code>, QuickJS, and FFmpegKit right inside the APK. Just install and start downloading.",
    "faq.q2": "Do I need Spotify API keys or developer credentials?",
    "faq.a2":
      "Not for everyday use — Trackly works automatically without API keys. If you download Spotify playlists with more than 100 tracks, you can optionally add your own Client ID and Secret under <strong>Settings → Spotify API</strong>.",
    "faq.q3": "Does it work on newer phones like Pixel 9/10 with 16 KB memory pages?",
    "faq.a3":
      "Yes. All native binaries (Chaquopy Python 3.14, FFmpegKit 16KB, and QuickJS) are 16 KB page-aligned (<code>0x4000</code>) and verified on Android 15/16/17.",
    "faq.q4": "Where are downloaded songs, albums, and .lrc lyrics saved?",
    "faq.a4":
      "By default in <code>Music/Trackly</code> via MediaStore (with an automatic subfolder per album or playlist so they appear neatly in every player), and synced lyrics in <code>Download/Trackly</code>. You can also choose any custom folder in Settings.",
    "faq.q5": "Why is the APK ~83 MB?",
    "faq.a5":
      "Because it ships the complete Python 3.14 runtime, spotDL, yt-dlp, FFmpegKit (MP3/FLAC/OPUS/AAC/Vorbis codecs), and QuickJS for both <code>arm64-v8a</code> and <code>x86_64</code>, with zero external binary downloads or remote servers.",
    "bottomCta.title": "Take your music offline",
    "bottomCta.subtitle": "Open source, zero trackers, crafted with Material 3 Expressive.",
    "bottomCta.download": "Download",
    "footer.report": "Report an issue",
    "footer.note":
      "Trackly is an independent open-source frontend built on spotDL. It is not affiliated with or endorsed by Spotify or YouTube.",
    "mobileBar.aria": "Quick download",
    "mobileBar.download": "Download APK",
    toastCopied: "SHA-256 copied to clipboard",
    toastCopyFailed: "Could not copy automatically",
  },
};

const SCREEN_META = {
  es: {
    album: {
      alt: "Trackly resolviendo el álbum completo Random Access Memories de Daft Punk con subcarpeta automática y botón dividido",
      caption: "Álbumes y playlists listos en segundos con subcarpeta automática y selector de formato",
    },
    downloading: {
      alt: "Cola de descargas con progreso grupal por álbum e indicadores ondulados Material 3 Expressive",
      caption: "Progreso ondulado por álbum o playlist y servicio en segundo plano con notificación",
    },
    completed: {
      alt: "Canción MP3 320k completada y guardada en Music/Trackly con botón abrir y compartir",
      caption: "Guardado directo en Music/Trackly listo para cualquier reproductor",
    },
    settings: {
      alt: "Pantalla de ajustes de spotDL con estado del motor embebido y botones conectados",
      caption: "Control total del motor spotDL, subcarpetas, numeración, formatos y letras .lrc",
    },
  },
  en: {
    album: {
      alt: "Trackly resolving the full Random Access Memories album by Daft Punk with automatic subfolder and split download button",
      caption: "Full albums and playlists ready in seconds with automatic subfolder and quick format picker",
    },
    downloading: {
      alt: "Download queue showing album batch progress and Material 3 Expressive wavy progress indicators",
      caption: "Grouped album & playlist wavy progress running in a background foreground service",
    },
    completed: {
      alt: "Completed MP3 320k track saved to Music/Trackly with open and share actions",
      caption: "Saved straight to Music/Trackly and immediately visible in any Android player",
    },
    settings: {
      alt: "spotDL settings screen with embedded engine status and connected toggle buttons",
      caption: "Full control over spotDL, subfolders, track numbering, audio formats, and .lrc lyrics",
    },
  },
};

const FORMAT_DETAILS = {
  es: {
    mp3: {
      title: "MP3",
      codec: "libmp3lame",
      desc: "Compatibilidad universal con cualquier teléfono, auto, reproductor USB o DAC. Ideal con bitrate de 320 kbps y etiquetas ID3v2 completas.",
      bitrate: "320 kbps",
      tags: "ID3v2 + APIC + .lrc",
    },
    flac: {
      title: "FLAC",
      codec: "flac (sin pérdida)",
      desc: "Compresión sin pérdida con fidelidad bit-a-bit ideal para audífonos cableados, DAPs y bibliotecas Hi-Fi.",
      bitrate: "Sin pérdida (Auto)",
      tags: "Vorbis Comments + portada HD",
    },
    opus: {
      title: "OPUS",
      codec: "libopus",
      desc: "Máxima eficiencia acústica: excelente calidad percibida ocupando la mitad de espacio que MP3.",
      bitrate: "192 kbps / Auto",
      tags: "Opus Tags + carátula + .lrc",
    },
    m4a: {
      title: "M4A",
      codec: "aac",
      desc: "Contenedor MPEG-4 optimizado con AAC, ligero y ampliamente soportado en Android, macOS e iOS.",
      bitrate: "256 kbps",
      tags: "MP4 Atoms + portada HD",
    },
    ogg: {
      title: "OGG",
      codec: "libvorbis",
      desc: "Formato abierto Vorbis con excelente respuesta en frecuencias altas y soporte amplio en reproductores open source.",
      bitrate: "256 kbps",
      tags: "Vorbis Comments + .lrc",
    },
    wav: {
      title: "WAV",
      codec: "pcm_s16le",
      desc: "Audio PCM sin comprimir de 16 bits ideal para edición, DJing o software de producción móvil.",
      bitrate: "PCM sin comprimir",
      tags: "RIFF INFO + .lrc",
    },
  },
  en: {
    mp3: {
      title: "MP3",
      codec: "libmp3lame",
      desc: "Universal compatibility with every phone, car stereo, USB player, and DAC. Ideal at 320 kbps with full ID3v2 tags.",
      bitrate: "320 kbps",
      tags: "ID3v2 + APIC + .lrc",
    },
    flac: {
      title: "FLAC",
      codec: "flac (lossless)",
      desc: "Lossless compression with bit-accurate fidelity built for wired headphones, DAPs, and Hi-Fi music libraries.",
      bitrate: "Lossless (Auto)",
      tags: "Vorbis Comments + HD artwork",
    },
    opus: {
      title: "OPUS",
      codec: "libopus",
      desc: "Maximum acoustic efficiency: transparent perceived audio quality at roughly half the file size of MP3.",
      bitrate: "192 kbps / Auto",
      tags: "Opus Tags + cover art + .lrc",
    },
    m4a: {
      title: "M4A",
      codec: "aac",
      desc: "Compact MPEG-4 container using AAC, lightweight and widely supported across Android, macOS, and iOS.",
      bitrate: "256 kbps",
      tags: "MP4 Atoms + HD artwork",
    },
    ogg: {
      title: "OGG",
      codec: "libvorbis",
      desc: "Open Vorbis codec with crisp high-frequency reproduction and great support in open-source players.",
      bitrate: "256 kbps",
      tags: "Vorbis Comments + .lrc",
    },
    wav: {
      title: "WAV",
      codec: "pcm_s16le",
      desc: "Uncompressed 16-bit PCM audio tailored for editing, DJing, or mobile audio production workflows.",
      bitrate: "Uncompressed PCM",
      tags: "RIFF INFO + .lrc",
    },
  },
};

let currentLang = "es";
let currentScreenKey = "album";
let currentFormatKey = "mp3";

function detectInitialLang() {
  try {
    const param = new URLSearchParams(window.location.search).get("lang");
    if (param === "en" || param === "es") return param;
    const saved = localStorage.getItem("trackly-lang");
    if (saved === "en" || saved === "es") return saved;
  } catch (_) {}
  const navLang = (navigator.language || "es").toLowerCase();
  return navLang.startsWith("es") ? "es" : "en";
}

function showToast(message) {
  const toast = document.getElementById("toast");
  if (!toast) return;
  toast.textContent = message;
  toast.hidden = false;
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => {
    toast.hidden = true;
  }, 2400);
}

// 1. Bilingual i18n switcher (ES / EN)
const langButtons = document.querySelectorAll("[data-lang-btn]");
const showcaseImg = document.getElementById("showcase-img");
const showcaseCaption = document.getElementById("showcase-caption");
const fmtTitle = document.getElementById("fmt-title");
const fmtCodec = document.getElementById("fmt-codec");
const fmtDesc = document.getElementById("fmt-desc");
const fmtBitrate = document.getElementById("fmt-bitrate");
const fmtTags = document.getElementById("fmt-tags");

function renderFormatDetails(formatKey) {
  const table = FORMAT_DETAILS[currentLang] || FORMAT_DETAILS.es;
  const info = table[formatKey];
  if (!info) return;
  currentFormatKey = formatKey;
  if (fmtTitle) fmtTitle.textContent = info.title;
  if (fmtCodec) fmtCodec.textContent = info.codec;
  if (fmtDesc) fmtDesc.textContent = info.desc;
  if (fmtBitrate) fmtBitrate.textContent = info.bitrate;
  if (fmtTags) fmtTags.textContent = info.tags;
}

function renderScreenMeta(screenKey) {
  const table = SCREEN_META[currentLang] || SCREEN_META.es;
  const meta = table[screenKey];
  if (!meta) return;
  if (showcaseImg) showcaseImg.alt = meta.alt;
  if (showcaseCaption) showcaseCaption.textContent = meta.caption;
}

function applyLanguage(lang, persist = false) {
  currentLang = lang === "en" ? "en" : "es";
  const dict = TRANSLATIONS[currentLang];

  document.documentElement.lang = currentLang;
  document.title = dict.metaTitle;
  const metaDesc = document.querySelector('meta[name="description"]');
  if (metaDesc) metaDesc.setAttribute("content", dict.metaDesc);

  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.dataset.i18n;
    if (key && dict[key] !== undefined) {
      el.textContent = dict[key];
    }
  });

  document.querySelectorAll("[data-i18n-html]").forEach((el) => {
    const key = el.dataset.i18nHtml;
    if (key && dict[key] !== undefined) {
      el.innerHTML = dict[key];
    }
  });

  document.querySelectorAll("[data-i18n-aria]").forEach((el) => {
    const key = el.dataset.i18nAria;
    if (key && dict[key] !== undefined) {
      el.setAttribute("aria-label", dict[key]);
    }
  });

  langButtons.forEach((btn) => {
    const active = btn.dataset.langBtn === currentLang;
    btn.classList.toggle("is-active", active);
    btn.setAttribute("aria-pressed", active ? "true" : "false");
  });

  renderScreenMeta(currentScreenKey);
  renderFormatDetails(currentFormatKey);

  if (persist) {
    try {
      localStorage.setItem("trackly-lang", currentLang);
    } catch (_) {}
  }
}

langButtons.forEach((btn) => {
  btn.addEventListener("click", () => {
    applyLanguage(btn.dataset.langBtn, true);
  });
});

// 2. Light / Dark theme toggle
const themeBtn = document.getElementById("theme-toggle");
if (themeBtn) {
  themeBtn.addEventListener("click", () => {
    const root = document.documentElement;
    const prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
    const current = root.dataset.theme || (prefersDark ? "dark" : "light");
    const next = current === "dark" ? "light" : "dark";
    root.dataset.theme = next;
    try {
      localStorage.setItem("trackly-theme", next);
    } catch (_) {}
  });
}

// 3. Interactive Phone Screen Switcher
const screenButtons = document.querySelectorAll(".screen-switcher .seg-btn");
screenButtons.forEach((btn) => {
  btn.addEventListener("click", () => {
    screenButtons.forEach((b) => {
      b.classList.remove("is-active");
      b.setAttribute("aria-selected", "false");
    });
    btn.classList.add("is-active");
    btn.setAttribute("aria-selected", "true");

    currentScreenKey = btn.dataset.screenKey || "album";
    const meta = (SCREEN_META[currentLang] || SCREEN_META.es)[currentScreenKey];

    if (showcaseImg) {
      showcaseImg.classList.add("is-switching");
      const nextSrc = btn.dataset.screen;
      setTimeout(() => {
        showcaseImg.src = nextSrc;
        if (meta) showcaseImg.alt = meta.alt;
        showcaseImg.classList.remove("is-switching");
      }, 110);
    }
    if (showcaseCaption && meta) {
      showcaseCaption.textContent = meta.caption;
    }
  });
});

// 4. Interactive Audio Format Explorer
const formatButtons = document.querySelectorAll(".format-selector .seg-btn");
formatButtons.forEach((btn) => {
  btn.addEventListener("click", () => {
    const formatKey = btn.dataset.format;
    if (!formatKey) return;
    formatButtons.forEach((b) => {
      b.classList.remove("is-active");
      b.setAttribute("aria-selected", "false");
    });
    btn.classList.add("is-active");
    btn.setAttribute("aria-selected", "true");
    renderFormatDetails(formatKey);
  });
});

// 5. Copy SHA-256 Checksum
const copyBtn = document.getElementById("copy-sha-btn");
const shaEl = document.getElementById("apk-sha256");
if (copyBtn && shaEl) {
  copyBtn.addEventListener("click", async () => {
    const value = shaEl.textContent.trim();
    const dict = TRANSLATIONS[currentLang] || TRANSLATIONS.es;
    try {
      await navigator.clipboard.writeText(value);
      showToast(dict.toastCopied);
    } catch (_) {
      showToast(dict.toastCopyFailed);
    }
  });
}

// 6. Hydrate live latest GitHub Release info (graceful fallback to static v1.1.0)
async function syncLatestRelease() {
  try {
    const res = await fetch(RELEASE_API, {
      headers: { Accept: "application/vnd.github+json" },
    });
    if (!res.ok) return;
    const data = await res.json();
    const tag = data.tag_name;
    const apk =
      (data.assets || []).find((a) => /^trackly_v.+\.apk$/i.test(a.name)) ||
      (data.assets || []).find((a) => a.name.endsWith(".apk"));
    if (tag) {
      document.querySelectorAll("[data-release-tag]").forEach((el) => {
        el.textContent = tag;
      });
    }
    if (apk) {
      if (apk.name) {
        document.querySelectorAll("[data-apk-name]").forEach((el) => {
          el.textContent = apk.name;
        });
      }
      if (apk.browser_download_url) {
        document.querySelectorAll("[data-apk-link]").forEach((el) => {
          el.setAttribute("href", apk.browser_download_url);
        });
      }
      if (typeof apk.size === "number" && apk.size > 0) {
        const mb = `${(apk.size / (1024 * 1024)).toFixed(0)} MB`;
        document.querySelectorAll("[data-release-size]").forEach((el) => {
          el.textContent = mb;
        });
      }
      if (apk.digest && apk.digest.startsWith("sha256:") && shaEl) {
        shaEl.textContent = apk.digest.replace("sha256:", "");
      }
    }
  } catch (_) {
    // Keep pre-populated v1.1.0 defaults on offline or rate-limited requests
  }
}

applyLanguage(detectInitialLang(), false);
syncLatestRelease();
