# PureStream Studio

**PureStream Studio** is an online-only HD video streaming player for Android built with **Kotlin**, **Jetpack Compose (Material 3)**, **Retrofit 2**, and **AndroidX Media3 (ExoPlayer)**, equipped with a **24-bit Audio DSP Engine** and an **Analog Hi-Fi Studio UI**.

It works immediately out of the box with **no API keys required**, featuring zero-key YouTube search, Indonesian trending (`region=ID`), and direct stream resolution via multi-instance Piped API fallback (`OpenYouTubeApiService`), with Internet Archive & Wikimedia Commons HD streams as a secondary fallback.

## Key Features

- **Zero-Key YouTube Search & Direct Streaming:** Powered by Retrofit 2 + Gson + OkHttp (`OpenYouTubeApiService` & `OpenYouTubeRepository`), automatically falling back across public Piped API instances (`pipedapi.kavin.rocks`, `pipedapi.leptons.xyz`, `api.piped.yt`, `pipedapi.adminforge.de`) for trending, live search, and HLS / adaptive HD video+audio resolution.
- **24-Bit / 32-Bit Float Audio Pipeline:** `HiResAudioRenderersFactory` configures Media3 `DefaultAudioSink` with float output and AudioTrack playback params, while `DefaultTrackSelector` prioritizes maximum audio bitrate and channel count (`Int.MAX_VALUE`).
- **USB DAC & Android 14+ Output Routing:** `HighResOutputManager` prioritizes USB DACs / wired headsets and configures `AudioMixerAttributes` (`ENCODING_PCM_24BIT_PACKED`) for external USB DACs on Android 14+, with selectable `48kHz`, `96kHz`, and `192kHz` rates.
- **Multi-Stage DSP Rack (`DynamicsProcessing` API 28+ with API < 28 fallback):**
  - 10-band Pre-EQ & Post-EQ (`31Hz`–`16kHz`, `-12dB` to `+12dB`)
  - Automatic negative Pre-Amp `InputGain` compensation proportional to the highest boosted band
  - Multi-Band Compressor (MBC) with adjustable Noise Gate (`-80dB` to `-20dB`) and Expander
  - Master Brickwall Limiter (`-1.0dB` threshold, `12:1` ratio, `1ms` attack)
  - `LoudnessEnhancer` (`0` to `+6dB`) and stereo `Virtualizer` (`0%` to `100%`)
- **Real-Time Analog VU Metering:** `RealTimeAudioMeter` uses `android.media.audiofx.Visualizer` to drive Left & Right spring-animated VU needles.
- **Preset Persistence:** `DspPresetManager` (`SharedPreferences` + `Gson`) stores built-in presets, custom user presets, and `lastActiveProfile` auto-restore.

## Project Structure

```
app/src/main/java/com/purestream/studio/
├── MainActivity.kt
├── audio/
│   ├── CleanVideoAudioEngine.kt
│   ├── HiResAudioRenderersFactory.kt
│   ├── HighResOutputManager.kt
│   └── RealTimeAudioMeter.kt
├── data/
│   └── DspPresetManager.kt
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

- `android.permission.INTERNET` & `android.permission.ACCESS_NETWORK_STATE` for online video search and ExoPlayer streaming.
- `android.permission.RECORD_AUDIO` (requested at runtime) for real-time `Visualizer` audio metering.
