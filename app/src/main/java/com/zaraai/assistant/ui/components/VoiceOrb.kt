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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.ui.theme.ElectricBlue
import com.zaraai.assistant.ui.theme.ElectricBlueSoft
import com.zaraai.assistant.ui.theme.StatusOffline
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraCyanSoft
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
    size: Dp = 200.dp
) {
    val transition = rememberInfiniteTransition(label = "jarvis_core")

    val breathe by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    VoiceState.LISTENING -> 820
                    VoiceState.SPEAKING -> 680
                    VoiceState.THINKING -> 1050
                    else -> 2500
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_breathe"
    )

    val cwRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    VoiceState.THINKING -> 2400
                    VoiceState.SPEAKING -> 4800
                    VoiceState.LISTENING -> 5200
                    else -> 11000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "cw_rotation"
    )

    val ccwRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    VoiceState.THINKING -> 1900
                    VoiceState.SPEAKING -> 3800
                    VoiceState.LISTENING -> 4200
                    else -> 8200
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ccw_rotation"
    )

    val particleOrbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_orbit"
    )

    val ripplePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (voiceState) {
                    VoiceState.LISTENING -> 1400
                    VoiceState.SPEAKING -> 1500
                    else -> 2600
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_phase"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 100),
        label = "smooth_level"
    )

    val primaryColor by animateColorAsState(
        targetValue = when {
            isMuted -> Color(0xFF566886)
            voiceState == VoiceState.LISTENING -> ZaraCyan
            voiceState == VoiceState.SPEAKING -> ZaraCyanSoft
            voiceState == VoiceState.THINKING -> ElectricBlueSoft
            voiceState == VoiceState.ERROR -> StatusOffline
            else -> ZaraCyan
        },
        label = "core_primary"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when {
            isMuted -> Color(0xFF283449)
            voiceState == VoiceState.SPEAKING -> ElectricBlue
            voiceState == VoiceState.LISTENING -> ElectricBlueSoft
            voiceState == VoiceState.THINKING -> ZaraCyan
            voiceState == VoiceState.ERROR -> StatusOffline.copy(alpha = 0.7f)
            else -> ElectricBlue
        },
        label = "core_secondary"
    )

    val accentColor by animateColorAsState(
        targetValue = when {
            voiceState == VoiceState.SPEAKING -> ZaraVioletSoft
            else -> ElectricBlueSoft
        },
        label = "core_accent"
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
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = this.size.minDimension
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val center = Offset(cx, cy)
            val scale = breathe + (smoothLevel * 0.08f)

            // 1. Deep volumetric radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f),
                        secondaryColor.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = canvasSize * 0.50f * scale
                ),
                radius = canvasSize * 0.50f * scale,
                center = center
            )

            // 2. Expanding holographic energy ripples during active states
            if (!isMuted && (voiceState == VoiceState.LISTENING || voiceState == VoiceState.SPEAKING || voiceState == VoiceState.THINKING)) {
                for (r in 0..1) {
                    val p = (ripplePhase + r * 0.5f) % 1f
                    val rr = canvasSize * (0.28f + p * 0.21f)
                    val ra = (1f - p) * 0.52f
                    drawCircle(
                        color = if (r == 0) primaryColor.copy(alpha = ra) else secondaryColor.copy(alpha = ra * 0.8f),
                        radius = rr,
                        center = center,
                        style = Stroke(width = (canvasSize * 0.011f) * (1f - p * 0.5f))
                    )
                }
            }

            // 3. Faint precision outer calibration ring
            val tickOuterR = canvasSize * 0.455f
            drawCircle(
                color = primaryColor.copy(alpha = 0.16f),
                radius = tickOuterR,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // 4. Segmented arc-reactor degree ticks (rotating slowly clockwise)
            val tickCount = 60
            rotate(degrees = cwRotation * 0.35f, pivot = center) {
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
                    val isMajor = i % 5 == 0
                    val innerR = if (isMajor) canvasSize * 0.408f else canvasSize * 0.428f
                    val outerR = tickOuterR
                    val cosA = cos(angleRad).toFloat()
                    val sinA = sin(angleRad).toFloat()
                    drawLine(
                        color = if (isMajor) primaryColor.copy(alpha = 0.72f) else secondaryColor.copy(alpha = 0.30f),
                        start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                        end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                        strokeWidth = if (isMajor) canvasSize * 0.012f else canvasSize * 0.0055f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 5. Outer counter-rotating neon cyan arc ring
            val outerArcR = canvasSize * 0.382f
            val outerTopLeft = Offset(cx - outerArcR, cy - outerArcR)
            val outerArcSize = Size(outerArcR * 2f, outerArcR * 2f)
            rotate(degrees = cwRotation, pivot = center) {
                val sweepAngles = listOf(0f to 64f, 108f to 42f, 192f to 78f, 300f to 36f)
                sweepAngles.forEach { (start, sweep) ->
                    drawArc(
                        color = primaryColor.copy(alpha = 0.90f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = canvasSize * 0.022f, cap = StrokeCap.Round)
                    )
                }
            }

            // 6. Middle counter-rotating electric-blue segmented ring
            val midArcR = canvasSize * 0.326f
            val midTopLeft = Offset(cx - midArcR, cy - midArcR)
            val midArcSize = Size(midArcR * 2f, midArcR * 2f)
            rotate(degrees = ccwRotation, pivot = center) {
                for (seg in 0 until 6) {
                    val start = seg * 60f + 8f
                    drawArc(
                        color = if (seg % 2 == 0) secondaryColor.copy(alpha = 0.92f) else accentColor.copy(alpha = 0.56f),
                        startAngle = start,
                        sweepAngle = 38f,
                        useCenter = false,
                        topLeft = midTopLeft,
                        size = midArcSize,
                        style = Stroke(width = canvasSize * 0.017f, cap = StrokeCap.Round)
                    )
                }
            }

            // 7. Inner holographic scanner ring
            val innerRingR = canvasSize * 0.272f
            val innerTopLeft = Offset(cx - innerRingR, cy - innerRingR)
            val innerSize = Size(innerRingR * 2f, innerRingR * 2f)
            drawCircle(
                color = primaryColor.copy(alpha = 0.24f),
                radius = innerRingR,
                center = center,
                style = Stroke(width = 1.5f)
            )
            rotate(degrees = cwRotation * 1.45f, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            primaryColor.copy(alpha = 0.35f),
                            ZaraCyanSoft,
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = canvasSize * 0.015f, cap = StrokeCap.Round)
                )
            }

            // 8. Orbiting glowing energy particles
            val particleSpecs = listOf(
                Triple(0.47f, 1.0f, 0.014f),
                Triple(0.355f, -1.35f, 0.011f),
                Triple(0.435f, 0.72f, 0.009f),
                Triple(0.295f, -1.8f, 0.010f),
                Triple(0.40f, 1.55f, 0.008f),
                Triple(0.34f, 0.9f, 0.012f),
                Triple(0.46f, -0.65f, 0.009f),
                Triple(0.31f, 1.25f, 0.011f)
            )
            particleSpecs.forEachIndexed { idx, (radFactor, speed, dotSize) ->
                val a = particleOrbit * speed + idx * 0.85f
                val pr = canvasSize * radFactor
                val px = cx + cos(a) * pr
                val py = cy + sin(a) * pr
                val pColor = if (idx % 2 == 0) primaryColor else secondaryColor
                drawCircle(
                    color = pColor.copy(alpha = 0.28f),
                    radius = canvasSize * dotSize * 2.4f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = canvasSize * dotSize * 0.72f,
                    center = Offset(px, py)
                )
            }

            // 9. Pulsing inner holographic energy core sphere
            val coreR = canvasSize * 0.215f * (0.97f + (breathe - 1f) * 0.55f + smoothLevel * 0.09f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A2A48),
                        Color(0xFF05152A),
                        Color(0xFF020915)
                    ),
                    center = center,
                    radius = coreR
                ),
                radius = coreR,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.58f),
                        secondaryColor.copy(alpha = 0.26f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreR * 1.15f
                ),
                radius = coreR * 1.15f,
                center = center
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.92f), secondaryColor.copy(alpha = 0.65f))
                ),
                radius = coreR,
                center = center,
                style = Stroke(width = canvasSize * 0.012f)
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
            contentDescription = "Zara Energy Core",
            tint = if (isMuted) Color(0xFF7D91B2) else TextPrimary,
            modifier = Modifier.size(size * 0.20f)
        )
    }
}
