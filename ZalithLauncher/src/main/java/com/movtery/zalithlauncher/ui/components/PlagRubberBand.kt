/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */
package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.tokito.TokitoPerf
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Rubber band for the lists: when a list is already at its end (or at its top) and the finger keeps pushing, the whole list
 * follows the finger up or down (harder and harder, as if it was an elastic), and when the finger leaves the screen it springs
 * back to its place. A fast fling that hits the end gives a small bounce.
 *
 * It only moves a graphics layer (nothing is measured or drawn again, no recomposition), so it is cheap, and it does not limit
 * or pace the frames. It must come BEFORE the scrollable in the modifier chain, so the scrollable is its child.
 */
@Composable
fun Modifier.plagRubberBand(): Modifier {
    if (TokitoPerf.thermalUiConstrained()) return this

    val limit = with(LocalDensity.current) { 150.dp.toPx() }
    val scope = rememberCoroutineScope()
    var offset by remember { mutableFloatStateOf(0f) }
    val connection = remember(limit) {
        object : NestedScrollConnection {
            private var job: Job? = null

            private fun springBack(velocity: Float) {
                job?.cancel()
                job = scope.launch {
                    animate(
                        initialValue = offset,
                        targetValue = 0f,
                        initialVelocity = velocity,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)
                    ) { value, _ -> offset = value.coerceIn(-limit, limit) }
                    offset = 0f
                }
            }

            //the finger goes back against the stretch: the list comes back first, before anything else moves
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val current = offset
                if (source != NestedScrollSource.UserInput || current == 0f || available.y == 0f) return Offset.Zero
                if (available.y * current > 0f) return Offset.Zero
                job?.cancel()
                val next = if (current > 0f) (current + available.y).coerceAtLeast(0f) else (current + available.y).coerceAtMost(0f)
                offset = next
                return Offset(0f, next - current)
            }

            //the list could not use the movement of the finger (it is at the end or at the top): the list is stretched with it
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
                job?.cancel()
                val current = offset
                val resistance = (1f - abs(current) / limit).coerceAtLeast(0.05f)
                offset = (current + available.y * 0.6f * resistance).coerceIn(-limit, limit)
                return Offset(0f, available.y)
            }

            //the finger left the screen: it springs back
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset != 0f) springBack(0f)
                return Velocity.Zero
            }

            //a fling that reached the end with speed left over gives a small bounce
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y != 0f && offset == 0f) springBack(available.y * 0.12f)
                return Velocity.Zero
            }
        }
    }
    return this
        .nestedScroll(connection)
        .graphicsLayer { translationY = offset }
}
