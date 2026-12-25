/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.tokito.PlagColors
import com.movtery.zalithlauncher.tokito.TokitoPerf

/**
 * Plag Launcher r0.2.6: the progress of a download as a bar that fills the BACKGROUND of the row of the files, from the left,
 * while the files are downloaded. The bar uses the colors of the launcher (the Plag Colors when they are on, the colors of the
 * theme otherwise) and its colors move; a soft light runs over the filled part. When the progress is not known
 * ([progress] < 0 and [running]) a piece of the bar runs from side to side.
 *
 * The animation stops by itself while the launcher is lightened (clean menu, Summer mode, recording, game opening...), then the
 * bar is still and only the fill grows.
 *
 * @param progress from 0 to 1 (a negative number = not known)
 * @param running false = nothing is filled (waiting); a finished row is drawn with progress = 1
 */
@Composable
fun Modifier.plagProgressFill(
    progress: Float,
    running: Boolean = true,
    shape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalPlagPalette.current
    val plagPhase = LocalPlagPhase.current
    val still = TokitoPerf.cleanMenu() || TokitoPerf.lightUi()

    val indeterminate = running && progress < 0f
    val target = if (progress < 0f) 0f else progress.coerceIn(0f, 1f)
    val shown = animateFloatAsState(target, animationSpec = tween(350), label = "PlagProgressFill")

    //our own moving phase (0..1), used for the shimmer and for the colors of the theme (no Plag Colors)
    val moving = if (still) null else rememberInfiniteTransition(label = "PlagProgressFillMove")
    val phaseState = moving?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "PlagProgressFillPhase"
    )
    val themeColors = listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primary)

    return this
        .clip(shape)
        .drawBehind {
            val phase = phaseState?.value ?: 0f
            //the empty track
            drawRect(color = scheme.onSurface.copy(alpha = 0.06f), size = size)

            fun fillBrush(width: Float): Brush {
                if (palette != null) {
                    PlagColors.brush(palette, Size(width.coerceAtLeast(1f), size.height), if (still) 0f else plagPhase())?.let { return it }
                }
                val period = (width * 1.5f).coerceAtLeast(120f)
                val shift = phase * period
                return Brush.linearGradient(
                    colors = themeColors,
                    start = Offset(shift, 0f),
                    end = Offset(shift + period, 0f),
                    tileMode = TileMode.Repeated
                )
            }

            if (indeterminate) {
                //a piece of the bar that runs from side to side
                val piece = size.width * 0.38f
                val x = (size.width + piece) * phase - piece
                clipRect(left = x.coerceAtLeast(0f), right = (x + piece).coerceAtMost(size.width)) {
                    drawRect(brush = fillBrush(piece), alpha = 0.34f, topLeft = Offset(x, 0f), size = Size(piece, size.height))
                }
            } else {
                val width = size.width * shown.value
                if (width > 0.5f) {
                    clipRect(right = width) {
                        drawRect(brush = fillBrush(width), alpha = 0.36f, size = Size(width, size.height))
                        //the light that runs over the filled part
                        if (!still && running && target < 1f) {
                            val band = 64.dp.toPx()
                            val x = (width + band) * phase - band
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                                    startX = x,
                                    endX = x + band
                                ),
                                topLeft = Offset(x, 0f),
                                size = Size(band, size.height)
                            )
                        }
                    }
                    //the edge of the fill
                    drawRect(
                        color = Color.White.copy(alpha = if (target < 1f) 0.55f else 0f),
                        topLeft = Offset((width - 2.dp.toPx()).coerceAtLeast(0f), 0f),
                        size = Size(2.dp.toPx(), size.height)
                    )
                }
            }
        }
}
