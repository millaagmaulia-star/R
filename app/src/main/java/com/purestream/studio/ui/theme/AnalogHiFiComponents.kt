package com.purestream.studio.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.purestream.studio.audio.AudioOutputSpec
import com.purestream.studio.audio.VuMeterLevels
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object StudioColors {
    val BrushedTitaniumBg = Color(0xFF14171D)
    val ConsoleChassis = Color(0xFF1A1E26)
    val RecessedWell = Color(0xFF0E1015)
    val MetalBezel = Color(0xFF282E3A)
    val MetalHighlight = Color(0xFF3A4252)
    val WarmAmberGlow = Color(0xFFFFD580)
    val WarmAmberDeep = Color(0xFFE5A93C)
    val IndicatorLedOrange = Color(0xFFFF9800)
    val DacLockEmerald = Color(0xFF34D399)
    val PeakRed = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
    val VuBacklightTop = Color(0xFF3B2B13)
    val VuBacklightBottom = Color(0xFF1B140A)
}

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val AnalogStudioColorScheme = darkColorScheme(
    primary = StudioColors.WarmAmberGlow,
    onPrimary = Color(0xFF1A1200),
    primaryContainer = Color(0xFF3B2B13),
    onPrimaryContainer = StudioColors.WarmAmberGlow,
    secondary = StudioColors.IndicatorLedOrange,
    onSecondary = Color(0xFF1E1000),
    secondaryContainer = Color(0xFF33200B),
    onSecondaryContainer = StudioColors.WarmAmberGlow,
    tertiary = StudioColors.DacLockEmerald,
    background = StudioColors.BrushedTitaniumBg,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.ConsoleChassis,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.MetalBezel,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.MetalHighlight,
    error = StudioColors.PeakRed
)

private val AnalogStudioTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun PureStreamStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AnalogStudioColorScheme,
        typography = AnalogStudioTypography,
        content = content
    )
}

@Composable
fun BrushedTitaniumPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.ConsoleChassis,
        border = BorderStroke(1.dp, StudioColors.MetalBezel),
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF202530),
                            StudioColors.ConsoleChassis,
                            Color(0xFF151820)
                        )
                    )
                )
        ) {
            content()
        }
    }
}

/**
 * Left & Right physical-style analog VU meter gauges with warm amber backlit faces
 * and spring-physics needles driven in real time by RealTimeAudioMeter.
 */
@Composable
fun DualAnalogVuMeter(
    levels: VuMeterLevels,
    isBypassed: Boolean,
    modifier: Modifier = Modifier
) {
    BrushedTitaniumPanel(modifier = modifier.fillMaxWidth()) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusLedDot(
                        isLit = levels.isCapturing,
                        litColor = StudioColors.IndicatorLedOrange
                    )
                    Text(
                        text = "ANALOG OUTPUT LEVEL (dB RMS)",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioColors.TextSecondary
                    )
                }
                Text(
                    text = if (isBypassed) "DIRECT" else "DSP POST",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isBypassed) StudioColors.TextMuted else StudioColors.WarmAmberGlow
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleAnalogVuGauge(
                    channelLabel = "CH-L",
                    normalizedLevel = levels.leftChannel,
                    peakDb = levels.leftPeakDb,
                    modifier = Modifier.weight(1f)
                )
                SingleAnalogVuGauge(
                    channelLabel = "CH-R",
                    normalizedLevel = levels.rightChannel,
                    peakDb = levels.rightPeakDb,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SingleAnalogVuGauge(
    channelLabel: String,
    normalizedLevel: Float,
    peakDb: Float,
    modifier: Modifier = Modifier
) {
    val animatedLevel by animateFloatAsState(
        targetValue = normalizedLevel.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = 460f
        ),
        label = "vu_needle_$channelLabel"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioColors.RecessedWell)
            .border(1.5.dp, StudioColors.MetalBezel, RoundedCornerShape(12.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF4F3816),
                            StudioColors.VuBacklightTop,
                            StudioColors.VuBacklightBottom
                        )
                    )
                )
                .border(1.dp, Color(0xFF47371B), RoundedCornerShape(8.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pivot = Offset(size.width * 0.5f, size.height * 0.94f)
                val radius = size.height * 0.78f

                // Scale arc from -138 deg to -42 deg (sweep 96 deg)
                val startAngle = -138f
                val totalSweep = 96f
                val safeSweep = totalSweep * 0.74f
                val redSweep = totalSweep - safeSweep

                val arcRectTopLeft = Offset(pivot.x - radius, pivot.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                drawArc(
                    color = StudioColors.WarmAmberGlow.copy(alpha = 0.65f),
                    startAngle = startAngle,
                    sweepAngle = safeSweep,
                    useCenter = false,
                    topLeft = arcRectTopLeft,
                    size = arcSize,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )

                drawArc(
                    color = StudioColors.PeakRed.copy(alpha = 0.9f),
                    startAngle = startAngle + safeSweep,
                    sweepAngle = redSweep,
                    useCenter = false,
                    topLeft = arcRectTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Draw calibrated dB tick marks
                val tickCount = 12
                for (i in 0..tickCount) {
                    val frac = i / tickCount.toFloat()
                    val deg = startAngle + frac * totalSweep
                    val rad = deg * (PI / 180.0)
                    val innerR = if (i % 3 == 0) radius - 9.dp.toPx() else radius - 5.dp.toPx()
                    val outerR = radius + 2.dp.toPx()
                    val startPt = Offset(
                        pivot.x + (cos(rad) * innerR).toFloat(),
                        pivot.y + (sin(rad) * innerR).toFloat()
                    )
                    val endPt = Offset(
                        pivot.x + (cos(rad) * outerR).toFloat(),
                        pivot.y + (sin(rad) * outerR).toFloat()
                    )
                    val tickColor = if (frac > 0.74f) {
                        StudioColors.PeakRed
                    } else {
                        StudioColors.WarmAmberGlow.copy(alpha = 0.85f)
                    }
                    drawLine(
                        color = tickColor,
                        start = startPt,
                        end = endPt,
                        strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx()
                    )
                }

                // Needle shadow & illuminated needle arm
                val needleDeg = startAngle + animatedLevel * totalSweep
                val needleRad = needleDeg * (PI / 180.0)
                val needleLength = radius * 0.94f
                val tip = Offset(
                    pivot.x + (cos(needleRad) * needleLength).toFloat(),
                    pivot.y + (sin(needleRad) * needleLength).toFloat()
                )

                drawLine(
                    color = Color.Black.copy(alpha = 0.55f),
                    start = pivot + Offset(2f, 2f),
                    end = tip + Offset(2f, 2f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val needleColor = if (animatedLevel > 0.80f) {
                    StudioColors.PeakRed
                } else {
                    Color(0xFFFFE6A8)
                }
                drawLine(
                    color = needleColor,
                    start = pivot,
                    end = tip,
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Brass/Titanium pivot cap
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFE5C17B), Color(0xFF5D4620)),
                        center = pivot,
                        radius = 7.dp.toPx()
                    ),
                    radius = 7.dp.toPx(),
                    center = pivot
                )
            }

            // Channel & dB telemetry overlays inside meter glass
            Text(
                text = channelLabel,
                style = MaterialTheme.typography.labelSmall,
                color = StudioColors.WarmAmberGlow.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Text(
                text = if (peakDb <= -58f) "-∞ dB" else String.format(Locale.US, "%+.1f", peakDb),
                style = MaterialTheme.typography.labelSmall,
                color = if (peakDb > -3f) StudioColors.PeakRed else StudioColors.WarmAmberGlow,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Touch-draggable circular metallic rotary knob using Compose Canvas with glowing perimeter ticks.
 */
@Composable
fun AnalogRotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formattedValue: String,
    onValueChange: (Float) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var dragNormalized by remember(value) { mutableFloatStateOf(normalized) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StudioColors.RecessedWell.copy(alpha = 0.7f))
            .border(1.dp, StudioColors.MetalBezel, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = StudioColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Box(
            modifier = Modifier
                .size(98.dp)
                .minimumInteractiveComponentSize()
                .testTag(testTag)
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = {
                            dragNormalized = 0f
                            onValueChange(valueRange.start)
                        }
                    )
                }
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = {
                            dragNormalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val delta = (-dragAmount.y + dragAmount.x * 0.5f) / 240f
                            dragNormalized = (dragNormalized + delta).coerceIn(0f, 1f)
                            onValueChange(valueRange.start + dragNormalized * span)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = size.minDimension * 0.46f
                val knobRadius = size.minDimension * 0.34f

                val startDeg = 135f
                val sweepDeg = 270f
                val tickCount = 20

                // Perimeter glowing ticks
                for (i in 0..tickCount) {
                    val frac = i / tickCount.toFloat()
                    val deg = startDeg + frac * sweepDeg
                    val rad = deg * (PI / 180.0)
                    val isActive = enabled && frac <= normalized + 0.005f
                    val inner = outerRadius - 3.dp.toPx()
                    val outer = outerRadius + 2.dp.toPx()
                    drawLine(
                        color = if (isActive) {
                            StudioColors.WarmAmberGlow
                        } else {
                            StudioColors.MetalBezel
                        },
                        start = Offset(
                            center.x + (cos(rad) * inner).toFloat(),
                            center.y + (sin(rad) * inner).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(rad) * outer).toFloat(),
                            center.y + (sin(rad) * outer).toFloat()
                        ),
                        strokeWidth = if (isActive) 2.2.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Active glow halo arc
                if (enabled && normalized > 0.01f) {
                    drawArc(
                        color = StudioColors.IndicatorLedOrange.copy(alpha = 0.35f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg * normalized,
                        useCenter = false,
                        topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                        size = Size(outerRadius * 2f, outerRadius * 2f),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Metallic machined outer collar
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF454E5E), Color(0xFF1A1E26)),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    ),
                    radius = knobRadius + 3.dp.toPx(),
                    center = center
                )

                // Brushed titanium dial face
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF343B48), Color(0xFF1D222B), Color(0xFF13161C)),
                        center = center - Offset(knobRadius * 0.25f, knobRadius * 0.25f),
                        radius = knobRadius * 1.3f
                    ),
                    radius = knobRadius,
                    center = center
                )

                // Pointer indicator line on dial face
                val pointerDeg = startDeg + normalized * sweepDeg
                val pointerRad = pointerDeg * (PI / 180.0)
                val pStart = Offset(
                    center.x + (cos(pointerRad) * (knobRadius * 0.34f)).toFloat(),
                    center.y + (sin(pointerRad) * (knobRadius * 0.34f)).toFloat()
                )
                val pEnd = Offset(
                    center.x + (cos(pointerRad) * (knobRadius * 0.84f)).toFloat(),
                    center.y + (sin(pointerRad) * (knobRadius * 0.84f)).toFloat()
                )
                drawLine(
                    color = if (enabled) StudioColors.WarmAmberGlow else StudioColors.TextMuted,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = formattedValue,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) StudioColors.WarmAmberGlow else StudioColors.TextMuted
        )
    }
}

/**
 * Displays live DAC status (e.g. "24-BIT / 96.0 kHz") and quick sample rate selector pills.
 */
@Composable
fun HiResLedBadge(
    outputSpec: AudioOutputSpec,
    onSelectSampleRate: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val rateKhzLabel = String.format(Locale.US, "%.1f kHz", outputSpec.sampleRateHz / 1000f)

    BrushedTitaniumPanel(modifier = modifier.fillMaxWidth()) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusLedDot(
                        isLit = true,
                        litColor = if (outputSpec.isExternalDac) {
                            StudioColors.DacLockEmerald
                        } else {
                            StudioColors.IndicatorLedOrange
                        }
                    )
                    Column {
                        Text(
                            text = "${outputSpec.bitDepthLabel} / $rateKhzLabel",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = StudioColors.WarmAmberGlow
                        )
                        Text(
                            text = "${outputSpec.deviceTypeLabel} • ${outputSpec.deviceName}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = StudioColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (outputSpec.isBitPerfectActive) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = StudioColors.DacLockEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, StudioColors.DacLockEmerald.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "BIT-PERFECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.DacLockEmerald,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                outputSpec.supportedSampleRates.forEach { rateHz ->
                    val selected = outputSpec.sampleRateHz == rateHz
                    val pillText = "${rateHz / 1000}kHz"
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("sample_rate_${rateHz / 1000}khz")
                            .clickable { onSelectSampleRate(rateHz) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            Color(0xFF33240E)
                        } else {
                            StudioColors.RecessedWell
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) {
                                StudioColors.IndicatorLedOrange
                            } else {
                                StudioColors.MetalBezel
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusLedDot(
                                isLit = selected,
                                litColor = StudioColors.IndicatorLedOrange,
                                size = 6.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelMedium,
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
}

/**
 * Studio console vertical fader for the 10-band Graphic EQ (-12dB .. +12dB).
 */
@Composable
fun StudioVerticalEqFader(
    freqLabel: String,
    gainDb: Float,
    onGainChange: (Float) -> Unit,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.width(42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = String.format(Locale.US, "%+.0f", gainDb),
            style = MaterialTheme.typography.labelSmall,
            color = if (!enabled) {
                StudioColors.TextMuted
            } else if (gainDb > 0.2f || gainDb < -0.2f) {
                StudioColors.WarmAmberGlow
            } else {
                StudioColors.TextSecondary
            }
        )

        Box(
            modifier = Modifier
                .width(36.dp)
                .height(148.dp)
                .testTag(testTag)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = { onGainChange(0f) },
                        onTap = { offset ->
                            val frac = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            val mapped = (-12f + frac * 24f).coerceIn(-12f, 12f)
                            val snapped = (mapped * 2f).roundToInt() / 2f
                            onGainChange(snapped)
                        }
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val mapped = (-12f + frac * 24f).coerceIn(-12f, 12f)
                        val snapped = (mapped * 2f).roundToInt() / 2f
                        onGainChange(snapped)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackX = size.width / 2f
                val topY = 12.dp.toPx()
                val bottomY = size.height - 12.dp.toPx()
                val trackHeight = bottomY - topY
                val centerY = topY + trackHeight / 2f

                // Recessed fader slot
                drawRoundRect(
                    color = StudioColors.RecessedWell,
                    topLeft = Offset(trackX - 3.dp.toPx(), topY),
                    size = Size(6.dp.toPx(), trackHeight),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )

                // Center 0 dB tick
                drawLine(
                    color = StudioColors.MetalHighlight,
                    start = Offset(4.dp.toPx(), centerY),
                    end = Offset(size.width - 4.dp.toPx(), centerY),
                    strokeWidth = 1.dp.toPx()
                )

                val norm = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
                val knobY = bottomY - norm * trackHeight

                // Active amber illumination from 0 dB to fader cap
                if (enabled) {
                    val activeTop = minOf(centerY, knobY)
                    val activeBottom = maxOf(centerY, knobY)
                    drawRoundRect(
                        color = StudioColors.IndicatorLedOrange.copy(alpha = 0.85f),
                        topLeft = Offset(trackX - 2.dp.toPx(), activeTop),
                        size = Size(4.dp.toPx(), (activeBottom - activeTop).coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // Brushed aluminum fader cap
                val capWidth = 24.dp.toPx()
                val capHeight = 14.dp.toPx()
                val capTopLeft = Offset(trackX - capWidth / 2f, knobY - capHeight / 2f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF4D5668), Color(0xFF262B35))
                    ),
                    topLeft = capTopLeft,
                    size = Size(capWidth, capHeight),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawLine(
                    color = if (enabled) StudioColors.WarmAmberGlow else StudioColors.TextMuted,
                    start = Offset(capTopLeft.x + 3.dp.toPx(), knobY),
                    end = Offset(capTopLeft.x + capWidth - 3.dp.toPx(), knobY),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = freqLabel,
            style = MaterialTheme.typography.labelSmall,
            color = StudioColors.TextSecondary
        )
    }
}

@Composable
fun StatusLedDot(
    isLit: Boolean,
    litColor: Color,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 8.dp
) {
    val drawColor = if (isLit) litColor else Color(0xFF2E333D)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(drawColor)
            .border(
                width = 0.8.dp,
                color = if (isLit) Color.White.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.4f),
                shape = CircleShape
            )
    )
}
