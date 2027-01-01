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

@Composable
fun VoiceOrb(
    voiceState: VoiceState,
    audioLevel: Float,
    isMuted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp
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
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = minDim * 0.28f
            val dynamicScale = breathe + smoothLevel * 0.16f
            val coreRadius = baseRadius * dynamicScale

            if (voiceState == VoiceState.LISTENING || voiceState == VoiceState.SPEAKING) {
                val rippleRadius = coreRadius + (minDim * 0.20f * ripplePhase)
                drawCircle(
                    color = primaryColor.copy(alpha = (1f - ripplePhase) * 0.36f),
                    radius = rippleRadius,
                    center = center,
                    style = Stroke(width = 2.5f)
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * 1.9f
                ),
                radius = coreRadius * 1.9f,
                center = center
            )

            val arcRadius = coreRadius * 1.24f
            drawArc(
                color = primaryColor.copy(alpha = 0.72f),
                startAngle = rotation,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
            drawArc(
                color = secondaryColor.copy(alpha = 0.65f),
                startAngle = -rotation * 1.2f + 180f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius * 1.12f, center.y - arcRadius * 1.12f),
                size = Size(arcRadius * 2.24f, arcRadius * 2.24f),
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A2A4A),
                        primaryColor.copy(alpha = 0.52f),
                        secondaryColor.copy(alpha = 0.62f)
                    ),
                    center = Offset(center.x - coreRadius * 0.25f, center.y - coreRadius * 0.25f),
                    radius = coreRadius * 1.4f
                ),
                radius = coreRadius,
                center = center
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.5f)
            )
        }

        val icon = when {
            isMuted -> Icons.Rounded.MicOff
            voiceState == VoiceState.SPEAKING -> Icons.Rounded.GraphicEq
            voiceState == VoiceState.THINKING -> Icons.Rounded.Psychology
            else -> Icons.Rounded.Mic
        }
        Icon(
            imageVector = icon,
            contentDescription = "Voice Control",
            tint = TextPrimary,
            modifier = Modifier.size(size * 0.19f)
        )
    }
}
