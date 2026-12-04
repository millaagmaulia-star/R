package com.purestream.studio

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.purestream.studio.audio.CleanVideoAudioEngine
import com.purestream.studio.data.DspPresetManager
import com.purestream.studio.ui.screens.AnalogStudioPlayerScreen
import com.purestream.studio.ui.screens.CuratedStreamCatalog
import com.purestream.studio.ui.screens.HomeSearchScreen
import com.purestream.studio.ui.screens.StreamCategory
import com.purestream.studio.ui.screens.VideoStreamItem
import com.purestream.studio.ui.theme.PureStreamStudioTheme
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
data class PlayerRoute(
    val streamId: String,
    val title: String,
    val channel: String,
    val streamUrl: String,
    val protocolBadge: String,
    val audioSpecBadge: String,
    val durationLabel: String,
    val isLive: Boolean
)

class MainActivity : ComponentActivity() {

    private lateinit var audioEngine: CleanVideoAudioEngine
    private lateinit var presetManager: DspPresetManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        presetManager = DspPresetManager(applicationContext)
        audioEngine = CleanVideoAudioEngine(applicationContext).apply {
            val savedSession = presetManager.getLastActiveState()
            setSampleRate(savedSession.sampleRateHz)
            applyDspSettings(savedSession.toDspSettings())
        }

        setContent {
            PureStreamStudioTheme {
                val navController = rememberNavController()
                val outputSpec by audioEngine.outputManager.outputSpec.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = HomeRoute
                ) {
                    composable<HomeRoute> {
                        HomeSearchScreen(
                            outputSpec = outputSpec,
                            onSelectVideo = { item ->
                                navController.navigate(
                                    PlayerRoute(
                                        streamId = item.id,
                                        title = item.title,
                                        channel = item.channel,
                                        streamUrl = item.streamUrl,
                                        protocolBadge = item.streamProtocolBadge,
                                        audioSpecBadge = item.audioSpecBadge,
                                        durationLabel = item.durationLabel,
                                        isLive = item.isLive
                                    )
                                )
                            }
                        )
                    }

                    composable<PlayerRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<PlayerRoute>()
                        val videoItem = remember(route) {
                            CuratedStreamCatalog.items.firstOrNull { it.id == route.streamId }
                                ?: VideoStreamItem(
                                    id = route.streamId,
                                    title = route.title,
                                    channel = route.channel,
                                    category = StreamCategory.LIVE,
                                    durationLabel = route.durationLabel,
                                    streamProtocolBadge = route.protocolBadge,
                                    audioSpecBadge = route.audioSpecBadge,
                                    streamUrl = route.streamUrl,
                                    thumbnailUrl = "",
                                    fallbackDrawable = R.drawable.img_studio_hero_1796405860092,
                                    isLive = route.isLive
                                )
                        }

                        AnalogStudioPlayerScreen(
                            videoItem = videoItem,
                            engine = audioEngine,
                            presetManager = presetManager,
                            onBack = {
                                audioEngine.player.pause()
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (::audioEngine.isInitialized) {
            audioEngine.release()
        }
        super.onDestroy()
    }
}
