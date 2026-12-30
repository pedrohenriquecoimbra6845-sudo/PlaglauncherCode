/*
 * Plag Launcher
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import coil3.compose.rememberAsyncImagePainter
import com.movtery.zalithlauncher.tokito.TokitoHomeMedia
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.tokito.PlagColors
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.PlagPalette
import com.movtery.zalithlauncher.tokito.TokitoPerf

/** A phase that never moves (the colors are still) */
private val ZeroPhase: () -> Float = { 0f }

/** The Plag Colors that are applied now (null = none): the theme provides it, the pieces that draw the gradient read it */
val LocalPlagPalette = staticCompositionLocalOf<PlagPalette?> { null }

/**
 * Where the animated gradient is now, from 0 to 1 (one full turn of the colors). It is a function on purpose: it is
 * only called inside the draw scopes, so the animation redraws those pieces and never composes anything again.
 */
val LocalPlagPhase = staticCompositionLocalOf<() -> Float> { ZeroPhase }

/**
 * The animation of the gradient of [palette]. One animation serves the whole launcher (the theme provides it), and it
 * does not run when the colors are still or when [enabled] is false. While the launcher relieves a short lag
 * ([TokitoPerf.lightUi]) the colors are held still where they were, for under a second, and then they go on: the
 * check is made inside the draw scopes (the function that is returned never changes), so a relief recomposes nothing.
 */
@Composable
fun rememberPlagPhase(
    palette: PlagPalette?,
    enabled: Boolean = true,
    clock: State<Long> = LocalPlagClock.current
): () -> Float {
    val speed = palette?.speed ?: 0
    if (!enabled || speed <= 0) return ZeroPhase
    val millis = when (speed) {
        1 -> 16000
        3 -> 3500
        else -> 7000
    }
    //One shared clock advances the gradient continuously without a separate animation per card.
    return remember(clock, millis) { { clock.loop(millis) } }
}

/** Draws the edge of [shape] with the gradient of [palette], over the content */
fun Modifier.plagGradientStroke(
    palette: PlagPalette,
    shape: Shape,
    phase: () -> Float,
    width: Dp = 1.5.dp
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val strokeWidth = width.toPx()
    onDrawWithContent {
        drawContent()
        val brush = PlagColors.brush(palette, size, phase())
        if (brush != null) {
            drawOutline(outline = outline, brush = brush, style = Stroke(width = strokeWidth))
        }
    }
}

/** Fills [shape] with the gradient of [palette], behind the content */
fun Modifier.plagGradientFill(
    palette: PlagPalette,
    shape: Shape,
    phase: () -> Float,
    alpha: Float = 1f
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    onDrawBehind {
        val brush = PlagColors.brush(palette, size, phase())
        if (brush != null) {
            drawOutline(outline = outline, brush = brush, alpha = alpha)
        }
    }
}

/**
 * The Plag Colors button treatment: the selected palette fills the button and draws its animated edge.
 * It is rendered in the draw phase, so the moving gradient does not recompose the button content.
 */
/** Shape selected by the Plag Launcher button editor. */
@Composable
fun launcherButtonShape(fallback: Shape): Shape = launcherButtonCorner(fallback)

/**
 * Shared launcher button treatment. Backgrounds and corner images are drawn before button content so icons and labels
 * remain visible. Only launcher controls use this modifier; in-game controls are not affected.
 */
@Composable
fun Modifier.plagButtonSurface(
    shape: Shape,
    selected: Boolean = false,
    strokeWidth: Dp = 1.5.dp
): Modifier {
    val style = AllSettings.launcherStyle.state
    val supported = style == LauncherStyle.LIQUID_GLASS ||
        style == LauncherStyle.NEON ||
        style == LauncherStyle.TRANSPARENT ||
        style == LauncherStyle.MINECRAFT
    val mode = AllSettings.launcherButtonBackground.state
    val opacity = AllSettings.launcherButtonOpacity.state.coerceIn(0, 100) / 100f
    val customColor = Color(AllSettings.launcherButtonBackgroundColor.state)
    val imageName = AllSettings.launcherButtonCornerGif.state
    val imageFile = remember(imageName) { TokitoHomeMedia.fileOf(imageName) }
    val imagePainter = if (supported && imageFile != null) rememberAsyncImagePainter(imageFile) else null
    val imageCount = AllSettings.launcherButtonCornerImageCount.state.coerceIn(1, 10)
    val palette = LocalPlagPalette.current
    val phase = if (!TokitoPerf.cleanMenu()) LocalPlagPhase.current else ZeroPhase
    val scheme = MaterialTheme.colorScheme
    //the "like the Layout buttons" fill: same gradient as the option cards of the Layouts tab, at the chosen opacity
    val themeBrush = remember(scheme.primary, scheme.secondary, scheme.surfaceContainerHigh, opacity) {
        val scale = opacity / 0.72f
        androidx.compose.ui.graphics.Brush.horizontalGradient(
            listOf(
                scheme.primary.copy(alpha = (0.20f * scale).coerceIn(0f, 1f)),
                scheme.secondary.copy(alpha = (0.12f * scale).coerceIn(0f, 1f)),
                scheme.surfaceContainerHigh.copy(alpha = (0.94f * scale).coerceIn(0f, 1f))
            )
        )
    }
    val baseColor = when (mode) {
        com.movtery.zalithlauncher.setting.LauncherButtonBackground.SOLID -> customColor
        else -> Color.Transparent
    }
    //New Year layout: glowing edge on the button (the color depends on where the button is, so some have other gradients)
    val newYear = com.movtery.zalithlauncher.tokito.PlagNewYearLayout.enabled()
    val newYearKey = if (newYear) androidx.compose.runtime.currentCompositeKeyHash else 0
    return this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = strokeWidth.toPx()
        val decorationSize = 18.dp.toPx().coerceAtMost(size.minDimension / 3f)
        onDrawWithContent {
            if (supported && mode == com.movtery.zalithlauncher.setting.LauncherButtonBackground.THEME && opacity > 0f) {
                drawOutline(outline = outline, brush = themeBrush)
            } else if (supported && mode == com.movtery.zalithlauncher.setting.LauncherButtonBackground.SOLID && opacity > 0f) {
                drawOutline(outline = outline, color = baseColor.copy(alpha = baseColor.alpha * opacity))
            } else if (!supported && palette != null && selected) {
                val brush = PlagColors.brush(palette, size, phase())
                if (brush != null) drawOutline(outline = outline, brush = brush)
            }
            if (palette != null && supported && selected) {
                val brush = PlagColors.brush(palette, size, phase())
                if (brush != null) drawOutline(outline = outline, brush = brush, alpha = 0.22f)
            }
            if (supported && imagePainter != null && imageFile != null && size.minDimension > 0f) {
                val positions = listOf(
                    0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f,
                    0.18f to 0f, 0.82f to 0f, 0.18f to 1f, 0.82f to 1f,
                    0f to 0.22f, 1f to 0.22f
                )
                positions.take(imageCount).forEach { (x, y) ->
                    val left = (size.width - decorationSize) * x
                    val top = (size.height - decorationSize) * y
                    translate(left = left, top = top) {
                        with(imagePainter) { draw(size = Size(decorationSize, decorationSize)) }
                    }
                }
            }
            drawContent()
            if (palette != null && AllSettings.plagPunkAnimation.state) {
                val brush = PlagColors.brush(palette, size, phase())
                if (brush != null) {
                    drawOutline(
                        outline = outline,
                        brush = brush,
                        alpha = if (selected) 1f else 0.24f,
                        style = Stroke(width = stroke)
                    )
                }
            }
            if (newYear) drawNewYearGlow(outline, stroke, newYearKey)
        }
    }
}

/** The glowing gradient edge of a button of the New Year layout and, for very few buttons, a small firework */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNewYearGlow(
    outline: androidx.compose.ui.graphics.Outline,
    stroke: Float,
    keyHash: Int
) {
    val layout = com.movtery.zalithlauncher.tokito.PlagNewYearLayout
    val t = layout.timeMs / 1000f
    val (a, b) = layout.palette(keyHash)
    val w = size.width.coerceAtLeast(1f)
    val shift = (t * 0.35f) % 1f
    val brush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(a, b, a),
        start = androidx.compose.ui.geometry.Offset(-w + shift * 2f * w, 0f),
        end = androidx.compose.ui.geometry.Offset(shift * 2f * w, size.height)
    )
    //some buttons (not all): a band of light that rises from the bottom of the button to the top, in the colors of the button
    if (layout.risesUp(keyHash)) {
        val cycle = 1.7f + Math.floorMod(keyHash, 4) * 0.35f
        val f = ((t + Math.floorMod(keyHash, 9) * 0.23f) % cycle) / cycle
        val bandH = size.height * 0.95f
        val centerY = size.height + bandH / 2f - f * (size.height + bandH)
        val clip = androidx.compose.ui.graphics.Path()
        when (outline) {
            is androidx.compose.ui.graphics.Outline.Rectangle -> clip.addRect(outline.rect)
            is androidx.compose.ui.graphics.Outline.Rounded -> clip.addRoundRect(outline.roundRect)
            is androidx.compose.ui.graphics.Outline.Generic -> clip.addPath(outline.path)
        }
        clipPath(clip) {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        androidx.compose.ui.graphics.Color.Transparent,
                        b.copy(alpha = 0.55f),
                        a.copy(alpha = 0.35f),
                        androidx.compose.ui.graphics.Color.Transparent
                    ),
                    startY = centerY - bandH / 2f,
                    endY = centerY + bandH / 2f
                )
            )
        }
    }
    drawOutline(outline = outline, brush = brush, alpha = 0.22f, style = Stroke(width = stroke * 4f))
    drawOutline(outline = outline, brush = brush, alpha = 0.95f, style = Stroke(width = stroke * 1.2f))
    if (layout.hasFireworks(keyHash)) {
        val period = 2.4f + Math.floorMod(keyHash, 5) * 0.3f
        val f = ((t + Math.floorMod(keyHash, 7) * 0.37f) % period) / period
        if (f < 0.8f) {
            val p = f / 0.8f
            val center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.5f)
            val reach = size.minDimension * 0.9f * (0.25f + 0.75f * p)
            for (k in 0 until 14) {
                val angle = k * 2f * Math.PI.toFloat() / 14f
                drawCircle(
                    color = if (k % 2 == 0) a else b,
                    radius = 2.4f * (1f - p) + 0.7f,
                    center = androidx.compose.ui.geometry.Offset(
                        center.x + kotlin.math.cos(angle) * reach * 1.6f,
                        center.y + kotlin.math.sin(angle) * reach
                    ),
                    alpha = (1f - p)
                )
            }
        }
    }
}

/**
 * The animated outline of the Plag Colors, for cards and panels. It does nothing when the colors are not applied or
 * the outline option is off, so it can be put on any piece without cost.
 */
@Composable
fun Modifier.plagOutline(shape: Shape, width: Dp = 1.5.dp): Modifier {
    val palette = LocalPlagPalette.current
    if (palette == null || !palette.outline || !AllSettings.plagPunkAnimation.state) return this
    return this.plagGradientStroke(palette, shape, if (AllSettings.plagPunkAnimation.state && !TokitoPerf.cleanMenu()) LocalPlagPhase.current else ZeroPhase, width)
}

/** The Plag Colors as the fill of a small piece (a selected mark, an indicator). Nothing when the colors are not applied. */
@Composable
fun Modifier.plagAccentFill(shape: Shape, alpha: Float = 1f): Modifier {
    val palette = LocalPlagPalette.current ?: return this
    return this.plagGradientFill(palette, shape, LocalPlagPhase.current, alpha)
}
