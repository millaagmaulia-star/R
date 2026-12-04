package com.purestream.studio

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purestream.studio.audio.AudioEngineHolder
import com.purestream.studio.audio.CleanVideoAudioEngine
import com.purestream.studio.data.DspPresetManager
import com.purestream.studio.data.UserLibraryManager
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.ui.components.FloatingMiniPlayerDock
import com.purestream.studio.ui.components.MiniPlayerBar
import com.purestream.studio.ui.components.PlayerDisplayMode
import com.purestream.studio.ui.screens.AnalogStudioPlayerScreen
import com.purestream.studio.ui.screens.HomeSearchScreen
import com.purestream.studio.ui.theme.PureStreamStudioTheme

class MainActivity : ComponentActivity() {

    private lateinit var audioEngine: CleanVideoAudioEngine
    private lateinit var presetManager: DspPresetManager
    private lateinit var userLibraryManager: UserLibraryManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        presetManager = DspPresetManager(applicationContext)
        userLibraryManager = UserLibraryManager(applicationContext)
        audioEngine = AudioEngineHolder.getOrCreate(applicationContext).apply {
            if (currentVideoItem == null) {
                val savedProfile = presetManager.getLastActiveProfile()
                setSampleRate(savedProfile.sampleRateHz)
                applyDspSettings(savedProfile.toDspSettings())
            }
        }

        setContent {
            PureStreamStudioTheme {
                val outputSpec by audioEngine.outputManager.outputSpec.collectAsStateWithLifecycle()
                val telemetry by audioEngine.telemetry.collectAsStateWithLifecycle()
                val dspSettings by audioEngine.dspSettings.collectAsStateWithLifecycle()

                var currentVideo by remember {
                    mutableStateOf<VideoStreamItem?>(audioEngine.currentVideoItem)
                }
                var displayMode by rememberSaveable {
                    mutableStateOf(
                        if (audioEngine.currentVideoItem != null) {
                            PlayerDisplayMode.MINI_BAR
                        } else {
                            PlayerDisplayMode.HIDDEN
                        }
                    )
                }
                var youtubeWebView by remember { mutableStateOf<WebView?>(null) }

                Box(modifier = Modifier.fillMaxSize()) {
                    HomeSearchScreen(
                        outputSpec = outputSpec,
                        userLibraryManager = userLibraryManager,
                        bottomOverlayPadding = when (displayMode) {
                            PlayerDisplayMode.MINI_BAR -> 112.dp
                            PlayerDisplayMode.FLOATING_DOCK -> 96.dp
                            else -> 24.dp
                        },
                        onSelectVideo = { item ->
                            val isSameVideo = currentVideo?.id == item.id &&
                                currentVideo?.streamUrl == item.streamUrl
                            currentVideo = item
                            displayMode = PlayerDisplayMode.FULL_PLAYER
                            if (isSameVideo && item.videoId.isBlank() && !audioEngine.player.isPlaying) {
                                audioEngine.togglePlayPause()
                            }
                        }
                    )

                    currentVideo?.let { activeVideo ->
                        AnalogStudioPlayerScreen(
                            videoItem = activeVideo,
                            isExpanded = displayMode == PlayerDisplayMode.FULL_PLAYER,
                            engine = audioEngine,
                            presetManager = presetManager,
                            userLibraryManager = userLibraryManager,
                            onWebViewReady = { wv -> youtubeWebView = wv },
                            onCollapseToMiniPlayer = {
                                displayMode = PlayerDisplayMode.MINI_BAR
                            }
                        )

                        AnimatedVisibility(
                            visible = displayMode == PlayerDisplayMode.MINI_BAR,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            MiniPlayerBar(
                                videoItem = activeVideo,
                                isPlaying = telemetry.isPlaying,
                                isBuffering = telemetry.isBuffering,
                                isDspActive = !dspSettings.isBypassed && telemetry.isDspEngineReady,
                                isYouTubeEmbed = activeVideo.videoId.isNotBlank(),
                                onTogglePlayPause = {
                                    if (activeVideo.videoId.isNotBlank()) {
                                        val js = if (telemetry.isPlaying) {
                                            "if(window.ytPlayer){ytPlayer.pauseVideo();}"
                                        } else {
                                            "if(window.ytPlayer){ytPlayer.playVideo();}"
                                        }
                                        youtubeWebView?.evaluateJavascript(js, null)
                                    } else {
                                        audioEngine.togglePlayPause()
                                    }
                                },
                                onCollapseToFloatingDock = {
                                    displayMode = PlayerDisplayMode.FLOATING_DOCK
                                },
                                onExpandToFullPlayer = {
                                    displayMode = PlayerDisplayMode.FULL_PLAYER
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = displayMode == PlayerDisplayMode.FLOATING_DOCK,
                            enter = scaleIn() + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomEnd)
                        ) {
                            FloatingMiniPlayerDock(
                                isPlaying = telemetry.isPlaying,
                                isDspActive = !dspSettings.isBypassed && telemetry.isDspEngineReady,
                                isYouTubeEmbed = activeVideo.videoId.isNotBlank(),
                                onRestoreMiniBar = {
                                    displayMode = PlayerDisplayMode.MINI_BAR
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations && ::audioEngine.isInitialized && !audioEngine.player.isPlaying) {
            AudioEngineHolder.releaseIfCreated()
        }
        super.onDestroy()
    }
}
