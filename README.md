# Trackly

Aplicación nativa de Android para descargar música desde Spotify usando **[spotDL 4.6.0](https://github.com/spotDL/spotify-downloader)** completamente embebido en el APK — sin PC ni Termux — diseñada siguiendo los lineamientos de **Material 3 Expressive**.

## Características principales

- **Motor `spotdl` 100% embebido en el dispositivo**:
  - Python `3.14` vía **Chaquopy 17.2.0** con `spotdl 4.6.0`, `yt-dlp`, `mutagen`, `ytmusicapi`, `syncedlyrics` y `spotipy`.
  - **FFmpegKit 16KB (`n6.0`)** ejecutado en proceso vía JNI + **QuickJS** (`libqjs.so`) alineados a páginas de **16 KB** (compatible con Android 15/16/17 y dispositivos Pixel 9/10).
- **Diseño Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0`):
  - `MaterialExpressiveTheme` con `MotionScheme.expressive()` y color dinámico (Material You).
  - Componentes expresivos: `ShortNavigationBar`, `SplitButtonLayout`, `LinearWavyProgressIndicator`, `CircularWavyProgressIndicator`, `ContainedLoadingIndicator`, `HorizontalFloatingToolbar`, grupos conectados de `ToggleButton` (`ButtonGroupDefaults`) y polígonos `MaterialShapes`.
- **Explorar y Compartir desde Spotify**:
  - Búsqueda por texto o pegado directo de URLs de Spotify (canciones, álbumes, playlists, artistas, `spotify.link`) y YouTube.
  - Recibe enlaces directamente desde el menú **"Compartir → Trackly"** de Spotify (`ACTION_SEND`).
  - Descarga individual, completa o por selección múltiple.
- **Cola en segundo plano (`ForegroundService`)**:
  - Descargas persistentes con notificación de progreso en vivo, cancelación y reintento.
  - Exportación automática a `Music/Trackly` mediante **MediaStore** o a cualquier carpeta elegida con **SAF** (`OpenDocumentTree`).
- **Ajustes completos de spotDL**:
  - Formatos: `MP3`, `FLAC`, `OPUS`, `M4A`, `OGG`, `WAV`.
  - Bitrate: `Auto`, `128k`, `192k`, `256k`, `320k`.
  - Letras sincronizadas (`.lrc`), carátula HD + etiquetas ID3 incrustadas, proveedores de audio, descargas simultáneas (1–3) y credenciales opcionales de la API oficial de Spotify.

## Requisitos para compilar

- **Android Studio** / **JDK 17+** (Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.5.0`)
- **Android SDK 37** (`compileSdk = 37`, `minSdk = 26`, `targetSdk = 36`)
- **Python 3.14** instalado en el equipo de compilación (usado por Chaquopy para resolver dependencias de Python)

## Compilación

```bash
./gradlew assembleDebug
```

El APK generado queda en `app/build/outputs/apk/debug/app-debug.apk`.

Para ejecutar las pruebas unitarias:

```bash
./gradlew testDebugUnitTest
```
