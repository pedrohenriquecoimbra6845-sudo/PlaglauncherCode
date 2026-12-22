/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.LauncherButtonBackground

/**
 * The "Buttons" customization (opacity, corners, background) only exists in four themes:
 * Liquid Glass, Neon, Transparent and Minecraft. PlagPunk keeps its own look.
 */
@Composable
fun launcherButtonsCustomizable(): Boolean {
    val style = AllSettings.launcherStyle.state
    return style == LauncherStyle.LIQUID_GLASS ||
        style == LauncherStyle.NEON ||
        style == LauncherStyle.TRANSPARENT ||
        style == LauncherStyle.MINECRAFT
}

/** The opacity at which the "Layouts" fill was designed (the default of the setting): this value gives exactly that look. */
private const val DESIGN_OPACITY = 0.72f

/**
 * The fill of the option cards of the "Layouts" tab (a soft gradient from the primary color through the secondary one to the
 * surface), so every option button of the launcher (switches, lists, sliders, home tiles, game menu) looks the same.
 *
 * With [customizable] (home tiles and menu buttons, not the settings cards) the "Buttons" settings apply in the four themes
 * that allow it: background transparent, one color or the Layout fill, with the chosen opacity.
 */
@Composable
fun Modifier.plagOptionFill(customizable: Boolean = false): Modifier {
    val colors = MaterialTheme.colorScheme
    val custom = customizable && launcherButtonsCustomizable()
    val mode = if (custom) AllSettings.launcherButtonBackground.state else LauncherButtonBackground.THEME
    val opacity = AllSettings.launcherButtonOpacity.state.coerceIn(0, 100) / 100f
    val solid = Color(AllSettings.launcherButtonBackgroundColor.state)
    val scale = if (custom) opacity / DESIGN_OPACITY else 1f
    val brush = remember(colors.primary, colors.secondary, colors.surfaceContainerHigh, scale) {
        Brush.horizontalGradient(
            listOf(
                colors.primary.copy(alpha = (0.20f * scale).coerceIn(0f, 1f)),
                colors.secondary.copy(alpha = (0.12f * scale).coerceIn(0f, 1f)),
                colors.surfaceContainerHigh.copy(alpha = (0.94f * scale).coerceIn(0f, 1f))
            )
        )
    }
    return when (mode) {
        LauncherButtonBackground.TRANSPARENT -> this
        LauncherButtonBackground.SOLID -> this.background(solid.copy(alpha = (solid.alpha * opacity).coerceIn(0f, 1f)))
        else -> this.background(brush)
    }
}

/**
 * The frame of a launcher button (home tiles, side buttons). In the four customizable themes the frame is a light border of
 * the theme only, and the fill comes from [plagOptionFill] (so transparent, one color and the opacity really show); in the
 * other themes it is the normal panel of the style.
 */
@Composable
fun Modifier.launcherButtonPanel(shape: Shape, tint: Color): Modifier {
    if (!launcherButtonsCustomizable()) return this.tokitoPanel(shape = shape, tint = tint)
    val colors = MaterialTheme.colorScheme
    val framed = this.clip(shape)
    return when (AllSettings.launcherStyle.state) {
        LauncherStyle.NEON -> framed.border(
            1.5.dp,
            Brush.linearGradient(listOf(colors.primary, colors.secondary)),
            shape
        )
        LauncherStyle.MINECRAFT -> framed.border(2.dp, Color.Black.copy(alpha = 0.85f), shape)
        LauncherStyle.LIQUID_GLASS -> framed.border(1.2.dp, Color.White.copy(alpha = 0.35f), shape)
        else -> framed.border(1.dp, Color.White.copy(alpha = 0.20f), shape)
    }
}

/** Corner of the buttons: 0% is square, 100% is the most rounded (24 dp), only in the themes that allow it. */
@Composable
fun launcherButtonCorner(fallback: Shape): Shape {
    if (!launcherButtonsCustomizable()) return fallback
    val roundness = AllSettings.launcherButtonCornerRoundness.state.coerceIn(0, 100) / 100f
    return RoundedCornerShape((24f * roundness).dp)
}
