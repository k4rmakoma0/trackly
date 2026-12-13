const REPO = "k4rmakoma0/trackly";
const RELEASE_API = `https://api.github.com/repos/${REPO}/releases/latest`;

const FORMAT_DETAILS = {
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
};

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

// 1. Light / Dark theme toggle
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

// 2. Interactive Phone Screen Switcher
const screenButtons = document.querySelectorAll(".screen-switcher .seg-btn");
const showcaseImg = document.getElementById("showcase-img");
const showcaseCaption = document.getElementById("showcase-caption");

screenButtons.forEach((btn) => {
  btn.addEventListener("click", () => {
    screenButtons.forEach((b) => {
      b.classList.remove("is-active");
      b.setAttribute("aria-selected", "false");
    });
    btn.classList.add("is-active");
    btn.setAttribute("aria-selected", "true");

    if (showcaseImg) {
      showcaseImg.classList.add("is-switching");
      const nextSrc = btn.dataset.screen;
      const nextAlt = btn.dataset.alt || "";
      setTimeout(() => {
        showcaseImg.src = nextSrc;
        showcaseImg.alt = nextAlt;
        showcaseImg.classList.remove("is-switching");
      }, 110);
    }
    if (showcaseCaption && btn.dataset.caption) {
      showcaseCaption.textContent = btn.dataset.caption;
    }
  });
});

// 3. Interactive Audio Format Explorer
const formatButtons = document.querySelectorAll(".format-selector .seg-btn");
const fmtTitle = document.getElementById("fmt-title");
const fmtCodec = document.getElementById("fmt-codec");
const fmtDesc = document.getElementById("fmt-desc");
const fmtBitrate = document.getElementById("fmt-bitrate");
const fmtTags = document.getElementById("fmt-tags");

formatButtons.forEach((btn) => {
  btn.addEventListener("click", () => {
    const info = FORMAT_DETAILS[btn.dataset.format];
    if (!info) return;
    formatButtons.forEach((b) => {
      b.classList.remove("is-active");
      b.setAttribute("aria-selected", "false");
    });
    btn.classList.add("is-active");
    btn.setAttribute("aria-selected", "true");

    if (fmtTitle) fmtTitle.textContent = info.title;
    if (fmtCodec) fmtCodec.textContent = info.codec;
    if (fmtDesc) fmtDesc.textContent = info.desc;
    if (fmtBitrate) fmtBitrate.textContent = info.bitrate;
    if (fmtTags) fmtTags.textContent = info.tags;
  });
});

// 4. Copy SHA-256 Checksum
const copyBtn = document.getElementById("copy-sha-btn");
const shaEl = document.getElementById("apk-sha256");
if (copyBtn && shaEl) {
  copyBtn.addEventListener("click", async () => {
    const value = shaEl.textContent.trim();
    try {
      await navigator.clipboard.writeText(value);
      showToast("SHA-256 copiado al portapapeles");
    } catch (_) {
      showToast("No se pudo copiar automáticamente");
    }
  });
}

// 5. Hydrate live latest GitHub Release info (graceful fallback to static v1.1.0)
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

syncLatestRelease();
