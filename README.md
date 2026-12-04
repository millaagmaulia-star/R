# RSPstream

**RSPstream** is an online-only HD video streaming player for Android built with **Kotlin**, **Jetpack Compose (Material 3)**, **Retrofit 2**, **AndroidX Media3 (ExoPlayer)**, and an **Analog Hi-Fi Studio UI**.

It works out of the box with **zero API keys** and **zero microphone permissions**, combining zero-key **YouTube** search & `youtube-nocookie.com` embed playback with direct `.mp4` and `.webm` streaming from the **Internet Archive Advanced Search API** and **Wikimedia Commons Video API**.

## Key Features

- **Zero-Key YouTube & Direct `.mp4` Search + Pagination:** `OpenYouTubeRepository` (`ytInitialData` extraction, AllOrigins fallback, Piped fallback, and curated catalog) runs alongside `InternetArchiveApiService` & `WikimediaVideoApiService`, with **"Muat Lebih Banyak Video"** pagination.
- **24-Bit / 32-Bit Float Audio DSP Pipeline:**
  - `HiResAudioRenderersFactory` configures Media3 `DefaultAudioSink` with float output and `DefaultTrackSelector` prioritizes maximum bitrate and channel count.
  - Auto Pre-Amp `InputGain` compensation (`-0.7 * maxBoostDb`) prevents clipping when boosting Sub-Bass or EQ bands.
  - Sub-Bass Boost (`0dB` to `+14dB`), 10-band Parametric EQ (`31Hz`–`16kHz`, `-12dB` to `+12dB`), 3D Soundstage (`0%`–`100%`), Noise Gate (`-80dB` to `-20dB`), Clarity Loudness (`0dB` to `+6dB`), and Master Brickwall Limiter (`-1.5dB` threshold, `20:1` ratio).
  - Master Bypass switch with **`DSP ENGINE: ACTIVE (24-BIT FLOAT)`** LED status badge.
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
│   └── HighResOutputManager.kt
├── data/
│   ├── DspPresetManager.kt
│   └── UserLibraryManager.kt
├── network/
│   ├── OpenMediaApiModels.kt
│   ├── OpenMediaApiService.kt
│   └── OpenYouTubeApiService.kt
└── ui/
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
