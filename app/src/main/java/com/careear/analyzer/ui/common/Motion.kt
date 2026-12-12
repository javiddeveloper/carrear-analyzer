package com.careear.analyzer.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SweepGradientShader
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * While [active], a bright arc with a fading tail runs around the element's edge, one lap every
 * [periodMillis]. With [breathe] the arc also fades slowly in and out, for an invitation rather
 * than a busy signal. Turned off with the system's animation setting, like every Compose animation.
 */
fun Modifier.sweepBorder(
    active: Boolean,
    shape: Shape,
    color: Color,
    periodMillis: Int = 1400,
    width: Dp = 2.dp,
    breathe: Boolean = false,
    busyLabel: String? = null,
): Modifier = composed {
    if (!active) return@composed this
    val transition = rememberInfiniteTransition(label = "sweepBorder")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(periodMillis, easing = LinearEasing)), label = "angle")
    val glow by transition.animateFloat(
        initialValue = if (breathe) 0.35f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
    )
    this
        .then(if (busyLabel != null) Modifier.semantics { stateDescription = busyLabel } else Modifier)
        .drawWithContent {
            drawContent()
            val stroke = width.toPx()
            val outline = shape.createOutline(Size(size.width - stroke, size.height - stroke), layoutDirection, this)
            val c = color.copy(alpha = color.alpha * glow)
            val brush = object : ShaderBrush() {
                override fun createShader(size: Size): Shader = SweepGradientShader(
                    center = size.center,
                    colors = listOf(c.copy(alpha = 0f), c.copy(alpha = 0f), c.copy(alpha = c.alpha * 0.35f), c, c.copy(alpha = 0f)),
                    colorStops = listOf(0f, 0.45f, 0.75f, 0.97f, 1f),
                ).apply { setLocalMatrix(android.graphics.Matrix().apply { setRotate(angle, size.width / 2, size.height / 2) }) }
            }
            translate(stroke / 2, stroke / 2) { drawOutline(outline, brush, style = Stroke(stroke)) }
        }
}
