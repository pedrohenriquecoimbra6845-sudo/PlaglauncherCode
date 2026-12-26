/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The button follows the finger up or down, as far as the finger goes, stretching a little; when the finger leaves the
 * screen it springs back to its place. A tap still works as before.
 */
@Composable
fun Modifier.plagElasticDrag(): Modifier {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    return this
        //the gesture comes before the layer that moves, so the movement does not change what the finger measures
        .pointerInput(Unit) {
            var target = 0f
            val back: () -> Unit = {
                scope.launch {
                    offset.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
                }
            }
            detectVerticalDragGestures(
                onDragStart = { target = offset.value },
                onDragEnd = { back() },
                onDragCancel = { back() },
                onVerticalDrag = { change, amount ->
                    change.consume()
                    target += amount
                    scope.launch { offset.snapTo(target) }
                }
            )
        }
        .graphicsLayer {
            translationY = offset.value
            val stretch = (abs(offset.value) / 2500f).coerceAtMost(0.14f)
            scaleY = 1f + stretch
            scaleX = 1f - stretch * 0.5f
        }
}
