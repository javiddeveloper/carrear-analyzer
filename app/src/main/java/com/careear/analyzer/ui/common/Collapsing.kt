package com.careear.analyzer.ui.common

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt

/**
 * A header (tabs, chips) that slides away while the list below scrolls down and comes back on the
 * first move up, so the content gets the whole screen and the tabs are never more than a flick away.
 * When the finger lifts it settles fully open or fully closed, whichever is nearer.
 *
 * Put [connection] on a parent of both the header and the list (`Modifier.nestedScroll`) and
 * [Modifier.collapsingHeader] on the header.
 */
@Stable
class CollapsingHeaderState {
    internal var height by mutableIntStateOf(0)
    internal var offset by mutableFloatStateOf(0f)

    fun expand() { offset = 0f }

    /** Fully slid away: e.g. the moment to show the page's name in the top bar instead. */
    val collapsed: Boolean get() = height > 0 && offset <= -height + 1f

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val next = (offset + available.y).coerceIn(-height.toFloat(), 0f)
            val used = next - offset
            offset = next
            return Offset(0f, used)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val h = height.toFloat()
            if (offset < 0f && offset > -h) {
                animate(offset, if (offset > -h / 2) 0f else -h, animationSpec = tween(180)) { v, _ -> offset = v }
            }
            return Velocity.Zero
        }
    }
}

/** A header state that opens again whenever [resetKey] changes (another tab, another search). */
@Composable
fun rememberCollapsingHeader(resetKey: Any? = null): CollapsingHeaderState {
    val state = remember { CollapsingHeaderState() }
    LaunchedEffect(resetKey) { state.expand() }
    return state
}

fun Modifier.collapsingHeader(state: CollapsingHeaderState): Modifier = clipToBounds().layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    state.height = p.height
    val shown = (p.height + state.offset).roundToInt().coerceIn(0, p.height)
    layout(p.width, shown) { p.place(0, shown - p.height) }
}
