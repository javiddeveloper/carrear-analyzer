package com.careear.analyzer.ui.intro

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Material's emphasized easing: quick start, long soft landing. */
val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Fades in and rises 14dp, [index] steps (80 ms each) after the page's hero. */
fun Modifier.staggerIn(index: Int): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(180L + 80L * index)
        p.animateTo(1f, tween(450, easing = Emphasized))
    }
    val rise = with(LocalDensity.current) { 14.dp.toPx() }
    graphicsLayer { alpha = p.value; translationY = (1f - p.value) * rise }
}

/** What the hero icon does after it lands. */
enum class HeroMotion { None, Ring, Lock, Twinkle }

/**
 * The page's big icon: it springs in from 40%, then a soft ring keeps spreading from it.
 * [content] replaces the icon (the welcome page draws the app's mark).
 */
@Composable
fun HeroBadge(icon: ImageVector?, motion: HeroMotion = HeroMotion.None, content: (@Composable () -> Unit)? = null) {
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)) }
    val loop = rememberInfiniteTransition(label = "hero")
    val halo by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), initialStartOffset = StartOffset(600)), label = "halo")
    val primary = MaterialTheme.colorScheme.primary

    Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(84.dp)
                .graphicsLayer { scaleX = 0.95f + halo * 0.4f; scaleY = scaleX; alpha = (1f - halo) * 0.6f }
                .border(2.dp, primary.copy(alpha = 0.5f), RoundedCornerShape(28.dp)),
        )
        Box(
            Modifier.size(80.dp)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - 0.4f) / 0.6f).coerceIn(0f, 1f) }
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (content != null) content()
            else if (icon != null) Icon(icon, null, Modifier.size(40.dp).iconMotion(motion), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

private fun Modifier.iconMotion(motion: HeroMotion): Modifier = composed {
    when (motion) {
        HeroMotion.None -> this
        HeroMotion.Ring -> {
            // The bell swings from its top twice, then rests.
            val a = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(600)
                repeat(2) {
                    a.animateTo(0f, keyframes {
                        durationMillis = 1100
                        16f at 160; -14f at 330; 9f at 500; -5f at 660; 0f at 820
                    })
                }
            }
            graphicsLayer { rotationZ = a.value; transformOrigin = TransformOrigin(0.5f, 0.1f) }
        }
        HeroMotion.Lock -> {
            // The padlock drops shut.
            val y = remember { Animatable(-6f) }
            LaunchedEffect(Unit) { delay(500); y.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)) }
            val px = with(LocalDensity.current) { 1.dp.toPx() }
            graphicsLayer { translationY = y.value * px }
        }
        HeroMotion.Twinkle -> {
            val t = rememberInfiniteTransition(label = "twinkle")
            val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(600)), label = "tw")
            graphicsLayer { scaleX = 1f + v * 0.15f; scaleY = scaleX; rotationZ = v * 12f }
        }
    }
}

/**
 * The app's mark drawn in: three lines (the sources) run into one, then the gold dot (the result) pops.
 * Same shapes as the launcher icon, on its 512 grid.
 */
@Composable
fun KarjaMarkDrawn(size: androidx.compose.ui.unit.Dp = 48.dp) {
    val lines = listOf(0, 1, 2).map { i ->
        remember { Animatable(0f) }.also { a ->
            LaunchedEffect(Unit) { delay(350L + i * 100L); a.animateTo(1f, tween(650, easing = Emphasized)) }
        }
    }
    val dot = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(1100); dot.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    val paths = remember {
        listOf(
            Path().apply { moveTo(140f, 150f); cubicTo(230f, 150f, 250f, 256f, 330f, 256f) },
            Path().apply { moveTo(140f, 256f); lineTo(330f, 256f) },
            Path().apply { moveTo(140f, 362f); cubicTo(230f, 362f, 250f, 256f, 330f, 256f) },
        )
    }
    Canvas(Modifier.size(size)) {
        // The art spans x 118–404, y 128–384 of the grid: fit and centre it.
        val k = this.size.width / 300f
        translate(left = -110f * k, top = -106f * k) {
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                paths.forEachIndexed { i, path ->
                    val m = PathMeasure().apply { setPath(path, false) }
                    val part = Path()
                    m.getSegment(0f, m.length * lines[i].value, part, true)
                    drawPath(part, color, style = Stroke(width = 32f, cap = StrokeCap.Round))
                }
                if (dot.value > 0f) drawCircle(
                    Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)), startY = 212f, endY = 300f),
                    radius = 44f * dot.value, center = androidx.compose.ui.geometry.Offset(360f, 256f),
                )
            }
        }
    }
}

/** Step dots: the current one stretches and takes the brand colour; done ones stay coloured. */
@Composable
fun AnimatedDots(page: Int, count: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == page) 20.dp else 6.dp, tween(350, easing = Emphasized), label = "dotW")
            val c by animateColorAsState(
                if (i <= page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                tween(350), label = "dotC",
            )
            Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).background(c, CircleShape))
        }
    }
}
