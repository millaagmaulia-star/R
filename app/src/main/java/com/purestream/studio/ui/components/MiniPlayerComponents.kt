package com.purestream.studio.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.ui.theme.StatusLedDot
import com.purestream.studio.ui.theme.StudioColors

enum class PlayerDisplayMode {
    HIDDEN,
    FULL_PLAYER,
    MINI_BAR,
    FLOATING_DOCK
}

@Composable
fun MiniPlayerBar(
    videoItem: VideoStreamItem,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isDspActive: Boolean,
    isYouTubeEmbed: Boolean,
    onTogglePlayPause: () -> Unit,
    onCollapseToFloatingDock: () -> Unit,
    onExpandToFullPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = StudioColors.ConsoleChassis,
            border = BorderStroke(1.dp, StudioColors.MetalHighlight),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF232936),
                                StudioColors.ConsoleChassis,
                                Color(0xFF12151C)
                            )
                        )
                    )
            ) {
                // Top-center collapse handle (▼) to shrink into the floating circular dock
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .testTag("mini_player_collapse_button")
                        .clickable(onClick = onCollapseToFloatingDock),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Hide mini player to floating button",
                            tint = StudioColors.WarmAmberGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "HIDE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = StudioColors.TextSecondary
                        )
                    }
                }

                // Main Mini-Player Row (tap anywhere on info area to expand to Full Player)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mini_player_bar")
                        .clickable(onClick = onExpandToFullPlayer)
                        .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 58.dp, height = 42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.RecessedWell)
                            .border(1.dp, StudioColors.MetalBezel, RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            model = videoItem.thumbnailUrl,
                            contentDescription = videoItem.title,
                            placeholder = painterResource(id = R.drawable.img_studio_hero_1796405860092),
                            error = painterResource(id = R.drawable.img_studio_hero_1796405860092),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = videoItem.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                            color = StudioColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val badgeBg = when {
                                isYouTubeEmbed -> Color(0xFF33240E)
                                isDspActive -> StudioColors.DacLockEmerald.copy(alpha = 0.16f)
                                else -> StudioColors.RecessedWell
                            }
                            val badgeBorder = when {
                                isYouTubeEmbed -> StudioColors.IndicatorLedOrange
                                isDspActive -> StudioColors.DacLockEmerald
                                else -> StudioColors.MetalBezel
                            }
                            val badgeTextColor = when {
                                isYouTubeEmbed -> StudioColors.WarmAmberGlow
                                isDspActive -> StudioColors.DacLockEmerald
                                else -> StudioColors.TextMuted
                            }
                            val badgeText = when {
                                isYouTubeEmbed -> "YT EMBED"
                                isDspActive -> "DSP ON"
                                else -> "DSP OFF"
                            }

                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = badgeBg,
                                border = BorderStroke(0.8.dp, badgeBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    StatusLedDot(
                                        isLit = isYouTubeEmbed || isDspActive,
                                        litColor = badgeBorder,
                                        size = 5.dp
                                    )
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = badgeTextColor
                                    )
                                }
                            }

                            Text(
                                text = videoItem.channel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = StudioColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Amber Play / Pause Button
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .testTag("mini_player_play_pause_button")
                            .clickable(onClick = onTogglePlayPause),
                        shape = CircleShape,
                        color = Color(0xFF33240E),
                        border = BorderStroke(1.2.dp, StudioColors.IndicatorLedOrange)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    color = StudioColors.WarmAmberGlow,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause playback" else "Resume playback",
                                    tint = StudioColors.WarmAmberGlow,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Expand ▲ Button
                    IconButton(
                        onClick = onExpandToFullPlayer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mini_player_expand_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Expand to full studio player",
                            tint = StudioColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingMiniPlayerDock(
    isPlaying: Boolean,
    isDspActive: Boolean,
    isYouTubeEmbed: Boolean,
    onRestoreMiniBar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "floating_dock_glow")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val ringColor = when {
        !isPlaying -> StudioColors.WarmAmberDeep
        !isYouTubeEmbed && isDspActive -> StudioColors.DacLockEmerald
        else -> StudioColors.IndicatorLedOrange
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 18.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .minimumInteractiveComponentSize()
                .shadow(14.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2D3444),
                            Color(0xFF1A1E26),
                            Color(0xFF0E1015)
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    color = if (isPlaying) ringColor.copy(alpha = pulseAlpha) else StudioColors.MetalHighlight,
                    shape = CircleShape
                )
                .testTag("floating_mini_player_dock")
                .clickable(onClick = onRestoreMiniBar),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                    contentDescription = "Restore mini player bar",
                    tint = if (isPlaying) ringColor else StudioColors.WarmAmberGlow,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = if (!isYouTubeEmbed && isDspActive) "DSP" else "PLAY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = StudioColors.TextSecondary
                )
            }

            StatusLedDot(
                isLit = isPlaying,
                litColor = ringColor,
                size = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
            )
        }
    }
}
