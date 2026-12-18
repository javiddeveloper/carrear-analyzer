package com.careear.analyzer.ui.analysis

import com.careear.analyzer.ui.theme.Space
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One share of a [Donut]. */
data class Slice(val label: String, val value: Int, val color: Color)

/** Status colours shared by every chart, so «met» looks the same everywhere. */
/** The four parts of a match, each in its own color everywhere. */
object PartColors {
    val skills = Color(0xFF1565C0)
    val experience = Color(0xFF2E7D32)
    val seniority = Color(0xFF7B1FA2)
    val domain = Color(0xFFEF6C00)
    val company = Color(0xFF00838F)
}

/**
 * A ring of equal segments, one per part, each filled as far as its 0-100 score in its own
 * color, with [center] inside.
 */
@Composable
fun SegmentRing(parts: List<Slice>, size: Dp, thickness: Dp, center: @Composable () -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(700)) }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = thickness.toPx()
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2)
            val gap = 8f
            val sweep = 360f / parts.size
            parts.forEachIndexed { i, p ->
                val start = -90f + i * sweep + gap / 2
                val full = sweep - gap
                drawArc(track, start, full, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                val filled = full * (p.value.coerceIn(0, 100) / 100f) * grow.value
                if (filled > 0f) drawArc(p.color, start, filled, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
            }
        }
        center()
    }
}

object ChartColors {
    val good = Color(0xFF34C46A)
    val mid = Color(0xFFF5B425)
    val bad = Color(0xFFF0605D)
    val info = Color(0xFF4D7CFF)
    val neutral = Color(0xFF7D7F8F)

    fun forScore(score: Int) = when {
        score >= 75 -> good
        score >= 50 -> mid
        else -> bad
    }
}

/**
 * A ring split into [slices], drawn clockwise from the top, with [center] in the middle.
 * Slices of zero are skipped; with nothing to show the ring stays grey.
 */
@Composable
fun Donut(slices: List<Slice>, size: Dp, thickness: Dp, center: @Composable () -> Unit) {
    val total = slices.sumOf { it.value.coerceAtLeast(0) }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(700)) }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = thickness.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (total == 0) return@Canvas
            val shown = slices.filter { it.value > 0 }
            // A small gap between slices keeps neighbours apart; one slice needs none.
            val gap = if (shown.size > 1) 3f else 0f
            var start = -90f
            shown.forEach { s ->
                val sweep = 360f * s.value / total * grow.value
                drawArc(s.color, start + gap / 2, (sweep - gap).coerceAtLeast(0.5f), false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        center()
    }
}

/** A single 0–100 value as a ring with the number inside. */
@Composable
fun ScoreRing(score: Int, size: Dp, thickness: Dp = size / 9) {
    val color = ChartColors.forScore(score)
    Donut(
        listOf(Slice("", score, color), Slice("", 100 - score, Color.Transparent)),
        size, thickness,
    ) {
        Text(
            "${fa(score)}٪",
            color = color,
            fontWeight = FontWeight.Bold,
            style = if (size >= 96.dp) MaterialTheme.typography.headlineSmall
            else if (size >= 64.dp) MaterialTheme.typography.titleMedium
            else MaterialTheme.typography.labelLarge,
        )
    }
}

/** A donut with its legend beside it; the centre shows [centerValue] over [centerLabel]. */
@Composable
fun DonutWithLegend(slices: List<Slice>, centerValue: String, centerLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Donut(slices, 112.dp, 16.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerValue, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(centerLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Legend(slices)
    }
}

@Composable
fun Legend(slices: List<Slice>) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        slices.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(s.color, CircleShape))
                Text(
                    "${s.label}: ${fa(s.value)} (${fa(s.value * 100 / total)}٪)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = Space.sm),
                )
            }
        }
    }
}
