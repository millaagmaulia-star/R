# PureStream Studio

**PureStream Studio** is a video-only online streaming player for Android built with **Kotlin**, **Jetpack Compose (Material 3)**, and **AndroidX Media3 (ExoPlayer)**, featuring a custom **24-bit Audio DSP Engine** and a tactile **Analog Hi-Fi Studio UI**.

## Key Features

- **Online Video Streaming (HLS, DASH, MP4):** Streams adaptive HLS (`.m3u8`), DASH (`.mpd`), and progressive HTTPS video feeds with zero local media scanning.
- **24-Bit / 32-Bit Float Audio Pipeline:** `HiResAudioRenderersFactory` configures Media3 `DefaultAudioSink` with float output and AudioTrack playback params, paired with a `DefaultTrackSelector` that prioritizes maximum audio bitrate and channel count (`Int.MAX_VALUE`).
- **USB DAC & Android 14+ Output Routing:** `HighResOutputManager` inspects `AudioDeviceInfo` (prioritizing USB DACs and wired headsets) and configures `AudioMixerAttributes` (`ENCODING_PCM_24BIT_PACKED`) on Android 14+ with selectable `48kHz`, `96kHz`, and `192kHz` rates.
- **Multi-Stage DSP Console (`DynamicsProcessing` API 28+ with API 24-27 fallback):**
  - 10-band Pre-EQ & Post-EQ (`31Hz`–`16kHz`, `-12dB` to `+12dB`)
  - Automatic negative Pre-Amp `InputGain` compensation to prevent digital clipping
  - Multi-Band Compressor (MBC) with configurable Noise Gate (`-80dB` to `-20dB`) and Expander
  - Master Brickwall Limiter (`-1.0dB` threshold, `12:1` ratio, `1ms` attack)
  - `LoudnessEnhancer` (`0` to `+6dB`) and stereo `Virtualizer` (`0%` to `100%`)
- **Real-Time Analog VU Metering:** `RealTimeAudioMeter` uses `android.media.audiofx.Visualizer` to compute stereo RMS amplitudes driving spring-animated Left/Right VU needles.
- **Persistent DSP Presets:** `DspPresetManager` (`SharedPreferences` + `Gson`) stores built-in presets (*Flat Studio*, *Deep Sub-Bass*, *Vocal Crystal*, *Cinema 3D*), custom user presets, and automatic session state restoration.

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
└── ui/
    ├── screens/
    │   ├── AnalogStudioPlayerScreen.kt
    │   └── HomeSearchScreen.kt
    └── theme/
        └── AnalogHiFiComponents.kt
```

## Permissions

- `android.permission.INTERNET` & `android.permission.ACCESS_NETWORK_STATE` for online video streaming.
- `android.permission.RECORD_AUDIO` (requested at runtime) for real-time `Visualizer` audio metering.

## Build Requirements

- Android Studio Ladybug / Meerkat or newer
- Android Gradle Plugin `9.1.1`, Kotlin `2.4.21`
- `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`
