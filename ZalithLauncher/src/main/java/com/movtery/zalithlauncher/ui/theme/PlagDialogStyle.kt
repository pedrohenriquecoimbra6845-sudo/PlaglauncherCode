/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.setting.AllSettings

/**
 * Returns a CornerBasedShape because MaterialTheme.shapes requires that exact shape family.
 * Plag Launcher r0.2.4: the windows over the launcher and over the game (dialogs, pop-ups, lists) in the layout that the player
 * chose: Liquid Glass (rounded glass with the rim of light), Transparent (soft panel with a thin line), Neon (line of light),
 * Minecraft (square stone with the bevel of the game's menus) and PlagPunk (cut corners with the LED border).
 */
@Composable
fun plagDialogShape(): CornerBasedShape = when (AllSettings.launcherStyle.state) {
    LauncherStyle.MINECRAFT -> RoundedCornerShape(0.dp)
    LauncherStyle.PLAGPUNK -> CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp)
    LauncherStyle.LIQUID_GLASS -> RoundedCornerShape(PlagCorners.of(24.dp))
    LauncherStyle.TRANSPARENT -> RoundedCornerShape(PlagCorners.of(18.dp))
    LauncherStyle.NEON -> RoundedCornerShape(PlagCorners.of(14.dp))
    LauncherStyle.NEWYEAR -> RoundedCornerShape(PlagCorners.of(18.dp))
}

/**
 * Draws the panel of a window the way the chosen layout wants it. A window is its own surface, so the blur of the launcher
 * wallpaper is not used; the glass and transparent panels get a dark veil below them so the letters are always readable.
 */
@Composable
fun Modifier.plagDialogPanel(
    shape: Shape = plagDialogShape(),
    tint: Color = MaterialTheme.colorScheme.surfaceContainerHigh
): Modifier {
    val style = AllSettings.launcherStyle.state
    val veil = if (style == LauncherStyle.LIQUID_GLASS || style == LauncherStyle.TRANSPARENT) {
        Modifier.background(Color.Black.copy(alpha = 0.32f), shape)
    } else {
        Modifier
    }
    return this
        .then(veil)
        .tokitoPanelFor(
            style = style,
            colors = MaterialTheme.colorScheme,
            shape = shape,
            tint = tint,
            fill = tint,
            backgroundShown = false,
            bordered = true,
            glassBlur = 0,
            applyGlass = false,
            glassMode = AllSettings.liquidGlassMode.state
        )
}

/**
 * Plag Launcher r0.2.4 OverFix: the outline of a window in the layout that the player chose. The old windows draw their panel
 * with a `Surface`, which takes this as its `border`.
 */
@Composable
fun plagDialogBorder(): BorderStroke {
    val cs = MaterialTheme.colorScheme
    return when (AllSettings.launcherStyle.state) {
        LauncherStyle.NEON -> BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(cs.primary, cs.secondary)))
        LauncherStyle.MINECRAFT -> BorderStroke(2.dp, Color.Black)
        LauncherStyle.LIQUID_GLASS -> BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f))
        LauncherStyle.TRANSPARENT -> BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
        LauncherStyle.PLAGPUNK -> BorderStroke(1.6.dp, Brush.horizontalGradient(listOf(cs.tertiary, cs.primary, cs.secondary)))
        LauncherStyle.NEWYEAR -> BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(cs.primary, cs.secondary, cs.tertiary)))
    }
}
