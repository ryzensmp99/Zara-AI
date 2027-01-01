package com.zaraai.assistant.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.ui.theme.StatusOffline
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraCyanSoft
import com.zaraai.assistant.ui.theme.ZaraViolet
import com.zaraai.assistant.ui.theme.ZaraVioletSoft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VoiceOrb(
    voiceState: VoiceState,
    audioLevel: Float,
    isMuted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 250.dp
) {
    val transition = rememberInfiniteTransition(label = "orb_animation")

    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    VoiceState.LISTENING -> 900
                    VoiceState.SPEAKING -> 720
                    VoiceState.THINKING -> 1100
                    else -> 2600
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breathe"
    )

    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (voiceState == VoiceState.THINKING) 2200 else 8000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )

    val ripplePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_ripple"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "orb_level"
    )

    val primaryColor by animateColorAsState(
        targetValue = when {
            isMuted -> Color(0xFF5D6B8A)
            voiceState == VoiceState.LISTENING -> ZaraCyan
            voiceState == VoiceState.SPEAKING -> ZaraVioletSoft
            voiceState == VoiceState.THINKING -> ZaraCyanSoft
            voiceState == VoiceState.ERROR -> StatusOffline
            else -> ZaraCyan
        },
        label = "orb_primary"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when {
            isMuted -> Color(0xFF2B344D)
            voiceState == VoiceState.SPEAKING -> ZaraCyan
            else -> ZaraViolet
        },
        label = "orb_secondary"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val center = Offset(cx, cy)
            val baseRadius = this.size.minDimension * 0.25f
            val activeBoost = if (voiceState == VoiceState.LISTENING || voiceState == VoiceState.SPEAKING) {
                smoothLevel * 18f
            } else {
                0f
            }

            // Expanding ripple rings when active
            val rippleActive = voiceState == VoiceState.LISTENING ||
                voiceState == VoiceState.SPEAKING ||
                voiceState == VoiceState.THINKING
            val ringCount = if (rippleActive) 3 else 1
            for (i in 0 until ringCount) {
                val progress = (ripplePhase + i / ringCount.toFloat()) % 1f
                val ringRadius = baseRadius * (1.1f + progress * (if (rippleActive) 0.9f else 0.45f)) + activeBoost * progress
                val ringAlpha = ((1f - progress) * if (rippleActive) 0.42f else 0.16f).coerceIn(0f, 1f)
                drawCircle(
                    color = if (i % 2 == 0) primaryColor.copy(alpha = ringAlpha) else secondaryColor.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Outer ambient nebula halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f),
                        secondaryColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 2.1f * breathe
                ),
                radius = baseRadius * 2.1f * breathe,
                center = center
            )

            // Waveform radial ticks
            val barCount = 32
            val waveBaseRadius = baseRadius * 1.32f
            for (i in 0 until barCount) {
                val angleDeg = (360f / barCount) * i + rotation * 0.4f
                val angleRad = angleDeg * (PI / 180.0)
                val wave = if (rippleActive) {
                    (0.35f + 0.65f * kotlin.math.abs(sin(angleRad * 3.0 + rotation * 0.05).toFloat())) *
                        (0.25f + smoothLevel * 0.75f)
                } else {
                    0.18f
                }
                val barLen = 6.dp.toPx() + wave * 15.dp.toPx()
                val start = Offset(
                    cx + (waveBaseRadius * cos(angleRad)).toFloat(),
                    cy + (waveBaseRadius * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    cx + ((waveBaseRadius + barLen) * cos(angleRad)).toFloat(),
                    cy + ((waveBaseRadius + barLen) * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (i % 2 == 0) primaryColor.copy(alpha = 0.75f) else secondaryColor.copy(alpha = 0.65f),
                    start = start,
                    end = end,
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Rotating orbital arcs
            val arcRadius = baseRadius * 1.18f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, primaryColor, secondaryColor, Color.Transparent),
                    center = center
                ),
                startAngle = rotation,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(cx - arcRadius, cy - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Core 3D-style glowing sphere
            val coreRadius = baseRadius * breathe + activeBoost * 0.35f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.90f),
                        primaryColor,
                        secondaryColor,
                        Color(0xFF0A1228)
                    ),
                    center = Offset(cx - coreRadius * 0.28f, cy - coreRadius * 0.28f),
                    radius = coreRadius * 1.45f
                ),
                radius = coreRadius,
                center = center
            )

            // Inner rim shine
            drawCircle(
                color = Color.White.copy(alpha = 0.25f),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        val icon = when {
            isMuted -> Icons.Rounded.MicOff
            voiceState == VoiceState.THINKING -> Icons.Rounded.Psychology
            voiceState == VoiceState.SPEAKING -> Icons.Rounded.GraphicEq
            else -> Icons.Rounded.Mic
        }
        Icon(
            imageVector = icon,
            contentDescription = "Voice Orb",
            tint = TextPrimary,
            modifier = Modifier.size(46.dp)
        )
    }
}
