# RSPstream

**RSPstream** is an online-only HD video streaming player for Android built with **Kotlin**, **Jetpack Compose (Material 3)**, **Retrofit 2**, **AndroidX Media3 (ExoPlayer + MediaSessionService)**, and an **Analog Hi-Fi Studio UI**.

It works out of the box with **zero API keys** and **zero microphone permissions**, prioritizing direct `.mp4` / `.webm` streams from the **Internet Archive Advanced Search API**, **Wikimedia Commons Video API**, and curated open HD streams (with automatic mirror fallback) so the real-time 24-bit Audio DSP Engine engages immediately, while preserving zero-key **YouTube** search & embed playback.

## Key Features

- **Direct `.mp4` First + Zero-Key YouTube Search & Pagination:** `VideoSearchViewModel` fetches Internet Archive MPEG4 and Wikimedia Commons videos first for full real-time DSP processing alongside `OpenYouTubeRepository`, with **"Muat Lebih Banyak Video"** pagination.
- **High-Impact Real-Time 24-Bit Audio DSP Pipeline:**
  - `AudioEngineHolder` + `HiResAudioRenderersFactory` configure a single persistent Media3 `ExoPlayer` with float output and `DefaultTrackSelector` prioritizing maximum bitrate and channel count.
  - Gentle Input Trim (`-0.35 * (boost - 4.0 dB)`, capped at `-4.5 dB`) preserves punch and loudness without clipping.
  - **Dual-Stage Deep Sub-Bass (`0%`–`100%`)**: Stage 1 low-shelf (`+15 dB` across 31–62 Hz) + Stage 2 punch peaking (`+9 dB` at 85–125 Hz).
  - **10-Band Studio EQ (`31Hz`–`16kHz`, `-15dB` to `+15dB`)**, **3D Soundstage (`0%`–`100%`)**, **Noise Gate (`-80dB` to `-20dB`)**, **3.2kHz Clarity Gain (`0dB` to `+8dB`)**, and **Master Brickwall Limiter (`-1.0dB` threshold, `16:1` ratio)**.
  - Master Bypass switch with **`DSP ENGINE: ACTIVE (REAL-TIME)`** LED status badge.
- **Continuous Background Playback, Mini-Player & Floating Dock:**
  - `PureStreamMediaService` (`MediaSessionService`) binds Lock Screen & notification playback controls (`Play/Pause`, `SeekBack`, `SeekForward`, artwork & metadata).
  - Collapsible Analog Hi-Fi **Mini-Player Bar** with `▼` **HIDE** handle shrinking into a glowing **Floating Circular Dock** in the bottom-right corner, plus `▲` expand back to Full Studio Player without interrupting playback.
- **USB DAC & Sample Rate Selector:** `HighResOutputManager` prioritizes USB DACs / wired headsets and exposes `48kHz`, `96kHz`, and `192kHz` selectors (`AudioMixerAttributes` 24-bit packed on Android 14+).
- **Persistent User Library & Presets (`SharedPreferences` + Gson):**
  - Built-in (`Flat Studio`, `Deep Sub-Bass`, `Vocal Crystal`, `Cinema 3D`) and custom DSP presets (`purestream_custom_presets`, `purestream_last_dsp`).
  - Search history chips up to 10 recent unique queries (`purestream_search_history`) with single-delete and **"Hapus Semua"**.
  - **"Jelajah"**, **"Favorit"**, and **"Riwayat"** tabs (`purestream_favorites`, `purestream_watch_history` up to 30 videos with **"Hapus Riwayat"**).

## Project Structure

```
app/src/main/java/com/purestream/studio/
├── MainActivity.kt
├── audio/
│   ├── CleanVideoAudioEngine.kt
│   ├── HiResAudioRenderersFactory.kt
│   ├── HighResOutputManager.kt
│   └── PureStreamMediaService.kt
├── data/
│   ├── DspPresetManager.kt
│   └── UserLibraryManager.kt
├── network/
│   ├── OpenMediaApiModels.kt
│   ├── OpenMediaApiService.kt
│   └── OpenYouTubeApiService.kt
└── ui/
    ├── components/
    │   └── MiniPlayerComponents.kt
    ├── screens/
    │   ├── AnalogStudioPlayerScreen.kt
    │   └── HomeSearchScreen.kt
    ├── theme/
    │   └── AnalogHiFiComponents.kt
    └── viewmodel/
        └── VideoSearchViewModel.kt
```

## Permissions

- `android.permission.INTERNET` & `android.permission.ACCESS_NETWORK_STATE` for online search and ExoPlayer streaming.
- `android.permission.FOREGROUND_SERVICE` & `android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK` for continuous Lock Screen & background playback via `PureStreamMediaService`.
