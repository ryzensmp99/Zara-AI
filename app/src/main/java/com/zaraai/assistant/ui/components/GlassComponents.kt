package com.zaraai.assistant.ui.components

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zaraai.assistant.ui.theme.DeepMidnight
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassSurface
import com.zaraai.assistant.ui.theme.ObsidianBg
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraViolet

@Composable
fun FuturisticBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
)
{
    val transition = rememberInfiniteTransition(label = "backdrop_glow")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_shift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(ObsidianBg, DeepMidnight, ObsidianBg)
                )
            )
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(ZaraCyan.copy(alpha = 0.11f), Color.Transparent),
                    center = Offset(220f + 160f * shift, 260f),
                    radius = 700f
                )
            )
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(ZaraViolet.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(900f - 180f * shift, 1400f),
                    radius = 820f
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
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
                        ZaraViolet.copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.06f)
                    )
                ),
                shape = shape
            ),
        shape = shape,
        color = backgroundColor,
        content = {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    )
}

@Composable
fun GlassPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ZaraCyan
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = GlassSurface,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun ZaraLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val transition = rememberInfiniteTransition(label = "zara_logo_glow")
    val glowPulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "z_pulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val radius = w.coerceAtMost(h) / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ZaraCyan.copy(alpha = 0.28f * glowPulse),
                        ZaraViolet.copy(alpha = 0.16f * glowPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0E1B33), Color(0xFF090F20))
                ),
                radius = radius * 0.80f,
                center = center
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(ZaraCyan.copy(alpha = 0.9f), ZaraViolet.copy(alpha = 0.85f))
                ),
                radius = radius * 0.80f,
                center = center,
                style = Stroke(width = w * 0.055f)
            )

            val left = w * 0.31f
            val right = w * 0.69f
            val top = h * 0.31f
            val bottom = h * 0.69f
            val zPath = Path().apply {
                moveTo(left, top)
                lineTo(right, top)
                lineTo(left, bottom)
                lineTo(right, bottom)
            }

            drawPath(
                path = zPath,
                brush = Brush.linearGradient(
                    colors = listOf(ZaraCyan, Color.White, ZaraViolet)
                ),
                style = Stroke(
                    width = w * 0.16f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                ),
                alpha = 0.22f * glowPulse
            )

            drawPath(
                path = zPath,
                brush = Brush.linearGradient(
                    colors = listOf(ZaraCyan, Color(0xFFE9F8FF), ZaraViolet)
                ),
                style = Stroke(
                    width = w * 0.095f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
