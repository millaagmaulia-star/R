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
import com.purestream.studio.audio.CleanVideoAudioEngine
import com.purestream.studio.data.DspPresetManager
import com.purestream.studio.data.UserLibraryManager
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.ui.screens.AnalogStudioPlayerScreen
import com.purestream.studio.ui.screens.HomeSearchScreen
import com.purestream.studio.ui.theme.PureStreamStudioTheme
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
data class PlayerRoute(
    val streamId: String,
    val title: String,
    val channel: String,
    val durationLabel: String,
    val resolutionLabel: String,
    val audioSpecBadge: String,
    val streamUrl: String,
    val thumbnailUrl: String,
    val sourceLabel: String = "ARCHIVE MP4",
    val videoId: String = ""
)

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
        audioEngine = CleanVideoAudioEngine(applicationContext).apply {
            val savedProfile = presetManager.getLastActiveProfile()
            setSampleRate(savedProfile.sampleRateHz)
            applyDspSettings(savedProfile.toDspSettings())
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
                            userLibraryManager = userLibraryManager,
                            onSelectVideo = { item ->
                                navController.navigate(
                                    PlayerRoute(
                                        streamId = item.id,
                                        title = item.title,
                                        channel = item.channel,
                                        durationLabel = item.durationLabel,
                                        resolutionLabel = item.resolutionLabel,
                                        audioSpecBadge = item.audioSpecBadge,
                                        streamUrl = item.streamUrl,
                                        thumbnailUrl = item.thumbnailUrl,
                                        sourceLabel = item.sourceLabel,
                                        videoId = item.videoId
                                    )
                                )
                            }
                        )
                    }

                    composable<PlayerRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<PlayerRoute>()
                        val videoItem = remember(route) {
                            VideoStreamItem(
                                id = route.streamId,
                                title = route.title,
                                channel = route.channel,
                                durationLabel = route.durationLabel,
                                resolutionLabel = route.resolutionLabel,
                                audioSpecBadge = route.audioSpecBadge,
                                streamUrl = route.streamUrl,
                                thumbnailUrl = route.thumbnailUrl,
                                sourceLabel = route.sourceLabel,
                                videoId = route.videoId
                            )
                        }

                        AnalogStudioPlayerScreen(
                            videoItem = videoItem,
                            engine = audioEngine,
                            presetManager = presetManager,
                            userLibraryManager = userLibraryManager,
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
