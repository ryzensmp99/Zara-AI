package com.zaraai.assistant.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.ui.theme.DeepMidnight
import com.zaraai.assistant.ui.theme.ElectricBlue
import com.zaraai.assistant.ui.theme.ElectricBlueSoft
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassSurface
import com.zaraai.assistant.ui.theme.GlassSurfaceStrong
import com.zaraai.assistant.ui.theme.GridLineColor
import com.zaraai.assistant.ui.theme.ObsidianBg
import com.zaraai.assistant.ui.theme.ObsidianDeep
import com.zaraai.assistant.ui.theme.StatusOnline
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.TextSecondary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraCyanSoft
import com.zaraai.assistant.ui.theme.ZaraViolet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun FuturisticBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "hud_backdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hud_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(ObsidianDeep, DeepMidnight, ObsidianBg, ObsidianDeep)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle radial cyan ambient core glow near top center
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ZaraCyan.copy(alpha = 0.14f),
                        ElectricBlue.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.46f + 0.08f * drift), h * 0.22f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * (0.46f + 0.08f * drift), h * 0.22f)
            )

            // Subtle electric blue glow near bottom right
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ElectricBlue.copy(alpha = 0.12f),
                        ZaraViolet.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.85f - 0.12f * drift), h * 0.84f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * (0.85f - 0.12f * drift), h * 0.84f)
            )

            // Faint sci-fi coordinate grid
            val step = 44.dp.toPx()
            val verticalAlpha = 0.045f
            val horizontalAlpha = 0.045f
            var x = 0f
            while (x <= w) {
                drawLine(
                    color = GridLineColor.copy(alpha = verticalAlpha),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y <= h) {
                drawLine(
                    color = GridLineColor.copy(alpha = horizontalAlpha),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
                y += step
            }

            // Tiny glowing grid intersection nodes
            var gx = step
            while (gx < w) {
                var gy = step
                while (gy < h) {
                    drawCircle(
                        color = ZaraCyan.copy(alpha = 0.075f),
                        radius = 1.6f,
                        center = Offset(gx, gy)
                    )
                    gy += step * 2f
                }
                gx += step * 2f
            }
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderColor: Color = GlassBorder,
    backgroundColor: Color = GlassSurface,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        borderColor,
                        ElectricBlue.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.06f)
                    )
                ),
                shape = shape
            ),
        shape = shape,
        color = backgroundColor,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GlassPillButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = ZaraCyan
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = GlassSurfaceStrong,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.65f),
                    ElectricBlue.copy(alpha = 0.35f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun ZaraLogo(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val transition = rememberInfiniteTransition(label = "logo_glow")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_pulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)

            // Ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ZaraCyan.copy(alpha = 0.38f * pulse),
                        ElectricBlue.copy(alpha = 0.14f * pulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = center
            )

            // Octagonal HUD emblem plate
            val c = w * 0.22f
            val frame = Path().apply {
                moveTo(c, w * 0.08f)
                lineTo(w - c, w * 0.08f)
                lineTo(w * 0.92f, c)
                lineTo(w * 0.92f, h - c)
                lineTo(w - c, h * 0.92f)
                lineTo(c, h * 0.92f)
                lineTo(w * 0.08f, h - c)
                lineTo(w * 0.08f, c)
                close()
            }
            drawPath(
                path = frame,
                color = GlassSurfaceStrong
            )
            drawPath(
                path = frame,
                brush = Brush.linearGradient(
                    colors = listOf(ZaraCyan.copy(alpha = pulse), ElectricBlue.copy(alpha = 0.85f))
                ),
                style = Stroke(width = w * 0.05f)
            )

            // Glowing geometric Z
            val zPath = Path().apply {
                moveTo(w * 0.30f, h * 0.32f)
                lineTo(w * 0.70f, h * 0.32f)
                lineTo(w * 0.30f, h * 0.68f)
                lineTo(w * 0.70f, h * 0.68f)
            }
            drawPath(
                path = zPath,
                color = ZaraCyan.copy(alpha = 0.38f * pulse),
                style = Stroke(
                    width = w * 0.15f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
            drawPath(
                path = zPath,
                brush = Brush.linearGradient(colors = listOf(ZaraCyanSoft, ElectricBlueSoft)),
                style = Stroke(
                    width = w * 0.085f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
fun OnlineStatusPill(
    label: String,
    dotColor: Color = StatusOnline,
    isPulsing: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "status_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_pulse"
    )
    val dotAlpha = if (isPulsing) pulse else 1f

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = RoundedCornerShape(50),
        color = GlassSurfaceStrong.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.48f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = 0.32f * dotAlpha))
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = dotColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        }
    }
}

@Composable
fun AudioWaveformVisualizer(
    voiceState: VoiceState,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 29
) {
    val transition = rememberInfiniteTransition(label = "waveform_anim")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    VoiceState.SPEAKING -> 950
                    VoiceState.LISTENING -> 850
                    VoiceState.THINKING -> 1400
                    else -> 2800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        val totalWidth = size.width
        val centerY = size.height / 2f
        val spacing = totalWidth / (barCount + 1)
        val barWidth = (spacing * 0.44f).coerceIn(2.5f, 7f)
        val maxBarHeight = size.height * 0.90f
        val centerIndex = (barCount - 1) / 2f
        val safeLevel = audioLevel.coerceIn(0f, 1f)

        for (i in 0 until barCount) {
            val distFromCenter = abs(i - centerIndex) / centerIndex.coerceAtLeast(1f)
            val envelope = (1f - distFromCenter * 0.72f).coerceIn(0.18f, 1f)

            val wave = when (voiceState) {
                VoiceState.LISTENING -> {
                    val dynamic = 0.25f + safeLevel * 0.75f
                    val harmonic = 0.55f + 0.45f * sin(phase * 2.0f + i * 0.65f)
                    (dynamic * harmonic * envelope).coerceIn(0.10f, 1f)
                }
                VoiceState.SPEAKING -> {
                    val h1 = sin(phase * 2.0f + i * 0.55f)
                    val h2 = sin(phase * 3.0f - i * 0.35f)
                    val combined = 0.48f + 0.34f * h1 + 0.18f * h2
                    (combined * envelope).coerceIn(0.12f, 1f)
                }
                VoiceState.THINKING -> {
                    val sweep = 0.5f + 0.5f * sin(phase - i * 0.42f)
                    (0.16f + 0.46f * sweep * envelope).coerceIn(0.10f, 0.72f)
                }
                VoiceState.ERROR -> {
                    (0.12f + 0.08f * abs(sin(phase + i * 0.5f))).coerceIn(0.10f, 0.24f)
                }
                VoiceState.IDLE -> {
                    val calm = 0.5f + 0.5f * sin(phase + i * 0.38f)
                    (0.09f + 0.16f * calm * envelope).coerceIn(0.08f, 0.28f)
                }
            }

            val barHeight = (maxBarHeight * wave).coerceAtLeast(4f)
            val x = spacing * (i + 1) - barWidth / 2f
            val top = centerY - barHeight / 2f

            val barColor = when (voiceState) {
                VoiceState.SPEAKING -> {
                    if (distFromCenter < 0.42f) ZaraCyanSoft else ElectricBlueSoft
                }
                VoiceState.LISTENING -> {
                    if (distFromCenter < 0.45f) ZaraCyan else ElectricBlue
                }
                VoiceState.THINKING -> ElectricBlueSoft.copy(alpha = 0.72f)
                else -> ZaraCyan.copy(alpha = 0.48f)
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ThinkingIndicatorBubble(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "thinking_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, delayMillis = 160, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, delayMillis = 320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
        color = GlassSurfaceStrong,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(ZaraCyan.copy(alpha = 0.72f), ElectricBlue.copy(alpha = 0.42f))
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Thinking",
                style = MaterialTheme.typography.bodyMedium,
                color = ZaraCyanSoft,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp
            )
            Spacer(modifier = Modifier.width(8.dp))
            listOf(dot1, dot2, dot3).forEachIndexed { idx, alpha ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (idx % 2 == 0) ZaraCyan.copy(alpha = alpha)
                            else ElectricBlueSoft.copy(alpha = alpha)
                        )
                )
                if (idx < 2) Spacer(modifier = Modifier.width(5.dp))
            }
        }
    }
}

@Composable
fun HudSectionLabel(
    text: String,
    color: Color = TextSecondary,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp,
        modifier = modifier
    )
}
