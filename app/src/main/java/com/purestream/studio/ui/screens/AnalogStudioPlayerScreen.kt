package com.purestream.studio.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.purestream.studio.audio.CleanVideoAudioEngine
import com.purestream.studio.audio.DspSettings
import com.purestream.studio.data.DspPresetManager
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.ui.theme.AnalogRotaryKnob
import com.purestream.studio.ui.theme.BrushedTitaniumPanel
import com.purestream.studio.ui.theme.DualAnalogVuMeter
import com.purestream.studio.ui.theme.HiResLedBadge
import com.purestream.studio.ui.theme.StatusLedDot
import com.purestream.studio.ui.theme.StudioColors
import com.purestream.studio.ui.theme.StudioVerticalEqFader
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun AnalogStudioPlayerScreen(
    videoItem: VideoStreamItem,
    engine: CleanVideoAudioEngine,
    presetManager: DspPresetManager,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val dspSettings by engine.dspSettings.collectAsStateWithLifecycle()
    val outputSpec by engine.outputManager.outputSpec.collectAsStateWithLifecycle()
    val telemetry by engine.telemetry.collectAsStateWithLifecycle()
    val vuLevels by engine.audioMeter.levels.collectAsStateWithLifecycle()

    var presets by remember { mutableStateOf(presetManager.getAllPresets()) }
    var activePresetId by remember {
        mutableStateOf(presetManager.getLastActiveProfile().activePresetId)
    }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    var hasRecordAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRecordAudioPermission = granted
        if (granted) {
            engine.refreshMeterPermission()
        }
    }

    val isYouTubeEmbed = videoItem.videoId.isNotBlank()
    var youtubeWebView by remember { mutableStateOf<WebView?>(null) }

    // Request RECORD_AUDIO once when entering studio player if not granted, for live VU metering
    LaunchedEffect(Unit) {
        if (!hasRecordAudioPermission) {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            engine.refreshMeterPermission()
        }
    }

    // Start streaming the selected video when screen opens or video changes
    LaunchedEffect(videoItem.videoId, videoItem.streamUrl, videoItem.audioStreamUrl) {
        if (isYouTubeEmbed) {
            engine.enterYouTubeEmbedMode()
        } else {
            engine.playStream(videoItem.streamUrl, videoItem.audioStreamUrl)
        }
    }

    // Persist active DSP state automatically whenever settings or sample rate change
    LaunchedEffect(dspSettings, activePresetId, outputSpec.sampleRateHz) {
        presetManager.saveLastActiveProfile(
            settings = dspSettings,
            activePresetId = activePresetId,
            sampleRateHz = outputSpec.sampleRateHz
        )
    }

    // Pause video cleanly on lifecycle background and clean up WebView
    DisposableEffect(lifecycleOwner, isYouTubeEmbed) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                engine.player.pause()
                youtubeWebView?.onPause()
                if (isYouTubeEmbed) {
                    engine.setYouTubeEmbedPlaybackState(isPlaying = false, isBuffering = false)
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                youtubeWebView?.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            engine.player.pause()
            if (isYouTubeEmbed) {
                engine.setYouTubeEmbedPlaybackState(isPlaying = false, isBuffering = false)
            }
            youtubeWebView?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            youtubeWebView = null
        }
    }

    BackHandler {
        onBack()
    }

    val updateDsp: (DspSettings, String?) -> Unit = { newSettings, newPresetId ->
        activePresetId = newPresetId
        engine.applyDspSettings(newSettings)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = StudioColors.BrushedTitaniumBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioColors.BrushedTitaniumBg)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top Studio Navigation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioColors.RecessedWell)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_to_catalog_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_catalog),
                            tint = StudioColors.WarmAmberGlow
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = videoItem.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val bitratePart = if (telemetry.bitrateKbps > 0) {
                            " • ${telemetry.bitrateKbps} kbps"
                        } else {
                            ""
                        }
                        Text(
                            text = "${telemetry.audioCodecLabel} • ${
                                String.format(
                                    Locale.US,
                                    "%.1f kHz",
                                    telemetry.streamSampleRateHz / 1000f
                                )
                            } • ${telemetry.channelCount}CH$bitratePart",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.WarmAmberGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StudioColors.ConsoleChassis,
                        border = BorderStroke(1.dp, StudioColors.MetalBezel)
                    ) {
                        Text(
                            text = videoItem.resolutionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                // 16:9 Video Player Surface (Official YouTube IFrame Embed or Media3 ExoPlayer)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                ) {
                    if (isYouTubeEmbed) {
                        YouTubeEmbedPlayerView(
                            videoId = videoItem.videoId,
                            onWebViewReady = { webView -> youtubeWebView = webView },
                            onStateChanged = { isPlaying, isBuffering, errorMsg ->
                                engine.setYouTubeEmbedPlaybackState(
                                    isPlaying = isPlaying,
                                    isBuffering = isBuffering,
                                    errorMessage = errorMsg
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("youtube_embed_webview")
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    layoutParams = FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    player = engine.player
                                    useController = true
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                                }
                            },
                            update = { view ->
                                if (view.player !== engine.player) {
                                    view.player = engine.player
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (telemetry.isBuffering) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = StudioColors.WarmAmberGlow,
                                strokeWidth = 3.dp
                            )
                        }
                    }

                    telemetry.errorMessage?.let { errorMsg ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.78f))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Stream Interrupted",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StudioColors.PeakRed
                                )
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = StudioColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = {
                                        if (isYouTubeEmbed) {
                                            engine.enterYouTubeEmbedMode()
                                            youtubeWebView?.let { wv ->
                                                wv.loadDataWithBaseURL(
                                                    "https://www.youtube-nocookie.com",
                                                    buildYouTubeEmbedHtml(videoItem.videoId),
                                                    "text/html",
                                                    "utf-8",
                                                    null
                                                )
                                            }
                                        } else {
                                            engine.playStream(
                                                videoItem.streamUrl,
                                                videoItem.audioStreamUrl
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioColors.IndicatorLedOrange,
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Retry Stream", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Scrollable Analog Hi-Fi DSP Console
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF181C24),
                                    StudioColors.BrushedTitaniumBg,
                                    Color(0xFF0E1015)
                                )
                            )
                        )
                        .padding(14.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Master DSP Bypass Header + Pre-Amp Headroom Readout
                    BrushedTitaniumPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusLedDot(
                                        isLit = !dspSettings.isBypassed,
                                        litColor = StudioColors.IndicatorLedOrange
                                    )
                                    Text(
                                        text = stringResource(R.string.dsp_console_title),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = StudioColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = if (dspSettings.isBypassed) {
                                        "BYPASSED • UNITY GAIN (0.0 dB)"
                                    } else {
                                        String.format(
                                            Locale.US,
                                            "PRE-AMP HEADROOM: %+.1f dB • BRICKWALL -1.0 dB",
                                            telemetry.preAmpCompensationDb
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dspSettings.isBypassed) {
                                        StudioColors.TextMuted
                                    } else {
                                        StudioColors.WarmAmberGlow
                                    }
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (dspSettings.isBypassed) "BYPASS" else "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dspSettings.isBypassed) {
                                        StudioColors.TextMuted
                                    } else {
                                        StudioColors.IndicatorLedOrange
                                    }
                                )
                                Switch(
                                    checked = !dspSettings.isBypassed,
                                    onCheckedChange = { active ->
                                        updateDsp(
                                            dspSettings.copy(isBypassed = !active),
                                            activePresetId
                                        )
                                    },
                                    modifier = Modifier.testTag("dsp_bypass_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = StudioColors.WarmAmberGlow,
                                        checkedTrackColor = Color(0xFF47300F),
                                        checkedBorderColor = StudioColors.IndicatorLedOrange,
                                        uncheckedThumbColor = StudioColors.TextSecondary,
                                        uncheckedTrackColor = StudioColors.RecessedWell,
                                        uncheckedBorderColor = StudioColors.MetalHighlight
                                    )
                                )
                            }
                        }
                    }

                    // 2. Preset Selector Row + Save & Delete Custom Preset
                    BrushedTitaniumPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "STUDIO DSP PRESETS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.TextSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val selectedCustom = presets.firstOrNull {
                                        it.id == activePresetId && it.isCustom
                                    }
                                    if (selectedCustom != null) {
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .testTag("delete_custom_preset_button")
                                                .clickable {
                                                    presets = presetManager.deleteCustomPreset(
                                                        selectedCustom.id
                                                    )
                                                    activePresetId = null
                                                },
                                            shape = RoundedCornerShape(8.dp),
                                            color = StudioColors.PeakRed.copy(alpha = 0.14f),
                                            border = BorderStroke(
                                                1.dp,
                                                StudioColors.PeakRed.copy(alpha = 0.5f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    horizontal = 8.dp,
                                                    vertical = 5.dp
                                                ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = stringResource(R.string.delete_preset),
                                                    tint = StudioColors.PeakRed,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Delete",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StudioColors.PeakRed
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .testTag("save_preset_button")
                                            .clickable { showSavePresetDialog = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF33240E),
                                        border = BorderStroke(
                                            1.dp,
                                            StudioColors.IndicatorLedOrange
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                horizontal = 10.dp,
                                                vertical = 5.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = stringResource(R.string.preset_save),
                                                tint = StudioColors.WarmAmberGlow,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Save Preset",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StudioColors.WarmAmberGlow
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presets.forEach { preset ->
                                    val selected = preset.id == activePresetId
                                    Surface(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .testTag("preset_chip_${preset.id}")
                                            .clickable {
                                                updateDsp(
                                                    preset.toDspSettings(
                                                        isBypassed = dspSettings.isBypassed
                                                    ),
                                                    preset.id
                                                )
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) {
                                            Color(0xFF33240E)
                                        } else {
                                            StudioColors.RecessedWell
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                StudioColors.IndicatorLedOrange
                                            } else {
                                                StudioColors.MetalBezel
                                            }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            StatusLedDot(
                                                isLit = selected,
                                                litColor = StudioColors.IndicatorLedOrange,
                                                size = 6.dp
                                            )
                                            Text(
                                                text = preset.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = if (selected) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                ),
                                                color = if (selected) {
                                                    StudioColors.WarmAmberGlow
                                                } else {
                                                    StudioColors.TextSecondary
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Dual Real-Time Analog VU Meter + Graceful Permission Prompt
                    DualAnalogVuMeter(
                        levels = vuLevels,
                        isBypassed = dspSettings.isBypassed
                    )

                    if (!hasRecordAudioPermission) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF2B200F),
                            border = BorderStroke(1.dp, StudioColors.IndicatorLedOrange.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = StudioColors.WarmAmberGlow
                                )
                                Text(
                                    text = stringResource(R.string.vu_permission_rationale),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = StudioColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        recordAudioPermissionLauncher.launch(
                                            Manifest.permission.RECORD_AUDIO
                                        )
                                    },
                                    modifier = Modifier.testTag("grant_vu_permission_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StudioColors.IndicatorLedOrange,
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Text(
                                        text = stringResource(R.string.vu_permission_grant),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 4. 24-Bit Hi-Res DAC Status & Sample Rate Selector
                    HiResLedBadge(
                        outputSpec = outputSpec,
                        onSelectSampleRate = { rateHz ->
                            engine.setSampleRate(rateHz)
                        }
                    )

                    // 5. Dual Metallic Rotary Knobs (Sub-Bass Boost & 3D Soundstage Virtualizer)
                    BrushedTitaniumPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnalogRotaryKnob(
                                label = stringResource(R.string.sub_bass_label),
                                value = dspSettings.subBassBoostDb,
                                valueRange = 0f..12f,
                                formattedValue = String.format(
                                    Locale.US,
                                    "+%.1f dB",
                                    dspSettings.subBassBoostDb
                                ),
                                onValueChange = { newSubBass ->
                                    val rounded = (newSubBass * 2f).roundToInt() / 2f
                                    updateDsp(
                                        dspSettings.copy(subBassBoostDb = rounded),
                                        null
                                    )
                                },
                                enabled = !dspSettings.isBypassed,
                                testTag = "knob_sub_bass",
                                modifier = Modifier.weight(1f)
                            )

                            AnalogRotaryKnob(
                                label = stringResource(R.string.virtualizer_label),
                                value = dspSettings.virtualizerStrength * 100f,
                                valueRange = 0f..100f,
                                formattedValue = "${(dspSettings.virtualizerStrength * 100f).roundToInt()}%",
                                onValueChange = { percent ->
                                    updateDsp(
                                        dspSettings.copy(
                                            virtualizerStrength = (percent / 100f).coerceIn(0f, 1f)
                                        ),
                                        null
                                    )
                                },
                                enabled = !dspSettings.isBypassed,
                                testTag = "knob_virtualizer",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 6. Noise Gate & Clarity Loudness Sliders
                    BrushedTitaniumPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Noise Gate (-80 dB to -20 dB)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${stringResource(R.string.noise_gate_label)} (MBC EXPANDER)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.TextSecondary
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.0f dB",
                                        dspSettings.noiseGateDb
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (!dspSettings.isBypassed) {
                                        StudioColors.WarmAmberGlow
                                    } else {
                                        StudioColors.TextMuted
                                    }
                                )
                            }
                            Slider(
                                value = dspSettings.noiseGateDb,
                                onValueChange = { gate ->
                                    updateDsp(
                                        dspSettings.copy(noiseGateDb = gate.roundToInt().toFloat()),
                                        null
                                    )
                                },
                                valueRange = -80f..-20f,
                                enabled = !dspSettings.isBypassed,
                                modifier = Modifier.testTag("slider_noise_gate"),
                                colors = SliderDefaults.colors(
                                    thumbColor = StudioColors.WarmAmberGlow,
                                    activeTrackColor = StudioColors.IndicatorLedOrange,
                                    inactiveTrackColor = StudioColors.RecessedWell
                                )
                            )

                            // Clarity Loudness Enhancer (0 dB to +6 dB)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${stringResource(R.string.loudness_label)} (LOUDNESS)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.TextSecondary
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "+%.1f dB",
                                        dspSettings.loudnessGainDb
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (!dspSettings.isBypassed) {
                                        StudioColors.WarmAmberGlow
                                    } else {
                                        StudioColors.TextMuted
                                    }
                                )
                            }
                            Slider(
                                value = dspSettings.loudnessGainDb,
                                onValueChange = { gain ->
                                    val snapped = (gain * 2f).roundToInt() / 2f
                                    updateDsp(
                                        dspSettings.copy(loudnessGainDb = snapped),
                                        null
                                    )
                                },
                                valueRange = 0f..6f,
                                enabled = !dspSettings.isBypassed,
                                modifier = Modifier.testTag("slider_loudness_gain"),
                                colors = SliderDefaults.colors(
                                    thumbColor = StudioColors.WarmAmberGlow,
                                    activeTrackColor = StudioColors.IndicatorLedOrange,
                                    inactiveTrackColor = StudioColors.RecessedWell
                                )
                            )
                        }
                    }

                    // 7. 10-Band Vertical Studio Faders (31Hz .. 16kHz)
                    BrushedTitaniumPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = StudioColors.WarmAmberGlow,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.eq_title),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StudioColors.TextSecondary
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .testTag("reset_eq_flat_button")
                                        .clickable(enabled = !dspSettings.isBypassed) {
                                            updateDsp(
                                                dspSettings.copy(eqBandsDb = List(10) { 0f }),
                                                "preset_flat_studio"
                                            )
                                        },
                                    shape = RoundedCornerShape(6.dp),
                                    color = StudioColors.RecessedWell,
                                    border = BorderStroke(1.dp, StudioColors.MetalBezel)
                                ) {
                                    Text(
                                        text = "FLAT 0dB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StudioColors.RecessedWell.copy(alpha = 0.65f))
                                    .border(1.dp, StudioColors.MetalBezel, RoundedCornerShape(12.dp))
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    CleanVideoAudioEngine.EQ_BAND_LABELS.forEachIndexed { idx, label ->
                                        StudioVerticalEqFader(
                                            freqLabel = label,
                                            gainDb = dspSettings.eqBandsDb.getOrElse(idx) { 0f },
                                            onGainChange = { newGain ->
                                                val updatedBands = dspSettings.eqBandsDb.toMutableList()
                                                while (updatedBands.size < 10) updatedBands.add(0f)
                                                updatedBands[idx] = newGain
                                                updateDsp(
                                                    dspSettings.copy(eqBandsDb = updatedBands),
                                                    null
                                                )
                                            },
                                            enabled = !dspSettings.isBypassed,
                                            testTag = "eq_fader_$idx"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showSavePresetDialog) {
        SavePresetDialog(
            onDismiss = { showSavePresetDialog = false },
            onSave = { name ->
                val saved = presetManager.saveCustomPreset(name, dspSettings)
                presets = presetManager.getAllPresets()
                activePresetId = saved.id
                showSavePresetDialog = false
            }
        )
    }
}

@Composable
private fun SavePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var presetName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.ConsoleChassis,
        titleContentColor = StudioColors.WarmAmberGlow,
        textContentColor = StudioColors.TextPrimary,
        title = {
            Text(
                text = stringResource(R.string.preset_save_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.preset_name_hint),
                        color = StudioColors.TextMuted
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_name_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StudioColors.IndicatorLedOrange,
                    unfocusedBorderColor = StudioColors.MetalBezel,
                    focusedTextColor = StudioColors.TextPrimary,
                    unfocusedTextColor = StudioColors.TextPrimary
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(presetName) },
                enabled = presetName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_save_preset_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.IndicatorLedOrange,
                    contentColor = Color.Black
                )
            ) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = StudioColors.TextSecondary)
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeEmbedPlayerView(
    videoId: String,
    onWebViewReady: (WebView) -> Unit,
    onStateChanged: (isPlaying: Boolean, isBuffering: Boolean, errorMsg: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var loadedVideoId by remember { mutableStateOf("") }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(AndroidColor.BLACK)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        // Clear buffering overlay once the embed frame finishes loading
                        onStateChanged(true, false, null)
                    }
                }
                addJavascriptInterface(
                    YouTubePlayerJsBridge(onStateChanged = onStateChanged),
                    "AndroidBridge"
                )
                onWebViewReady(this)
            }
        },
        update = { webView ->
            if (loadedVideoId != videoId && videoId.isNotBlank()) {
                loadedVideoId = videoId
                webView.loadDataWithBaseURL(
                    "https://www.youtube-nocookie.com",
                    buildYouTubeEmbedHtml(videoId),
                    "text/html",
                    "utf-8",
                    null
                )
            }
        },
        modifier = modifier
    )
}

private class YouTubePlayerJsBridge(
    private val onStateChanged: (isPlaying: Boolean, isBuffering: Boolean, errorMsg: String?) -> Unit
) {
    @JavascriptInterface
    fun onReady() {
        onStateChanged(true, false, null)
    }

    @JavascriptInterface
    fun onStateChange(state: Int) {
        when (state) {
            1 -> onStateChanged(true, false, null)   // YT.PlayerState.PLAYING
            3 -> onStateChanged(false, true, null)   // YT.PlayerState.BUFFERING
            2, 0 -> onStateChanged(false, false, null) // PAUSED / ENDED
        }
    }

    @JavascriptInterface
    fun onError(code: Int) {
        val msg = when (code) {
            101, 150 -> "Video owner disabled embedded playback (Code $code)"
            100 -> "Video not found or private (Code 100)"
            else -> "YouTube player error (Code $code)"
        }
        onStateChanged(false, false, msg)
    }
}

private fun buildYouTubeEmbedHtml(rawVideoId: String): String {
    val safeVideoId = rawVideoId.replace(Regex("[^A-Za-z0-9_-]"), "")
    val embedUrl =
        "https://www.youtube-nocookie.com/embed/$safeVideoId?autoplay=1&rel=0&modestbranding=1&playsinline=1&enablejsapi=1&origin=https://www.youtube-nocookie.com"
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              height: 100%;
              background-color: #000000;
              overflow: hidden;
            }
            iframe, #ytplayer {
              width: 100%;
              height: 100%;
              border: 0;
              display: block;
            }
          </style>
        </head>
        <body>
          <iframe
            id="ytplayer"
            src="$embedUrl"
            title="PureStream Studio Player"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
            allowfullscreen>
          </iframe>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer;
            function onYouTubeIframeAPIReady() {
              try {
                ytPlayer = new YT.Player('ytplayer', {
                  events: {
                    'onReady': function(event) {
                      try {
                        if (window.AndroidBridge) { window.AndroidBridge.onReady(); }
                        event.target.playVideo();
                      } catch (e) {}
                    },
                    'onStateChange': function(event) {
                      try {
                        if (window.AndroidBridge) { window.AndroidBridge.onStateChange(event.data); }
                      } catch (e) {}
                    },
                    'onError': function(event) {
                      try {
                        if (window.AndroidBridge) { window.AndroidBridge.onError(event.data); }
                      } catch (e) {}
                    }
                  }
                });
              } catch (e) {}
            }
          </script>
        </body>
        </html>
    """.trimIndent()
}

