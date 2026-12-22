/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush

/**
 * The fill of the option cards of the "Layouts" tab (a soft gradient from the primary color through the secondary one to the
 * surface), so every option button of the launcher (switches, lists, sliders, home tiles, game menu) looks the same.
 */
@Composable
fun Modifier.plagOptionFill(): Modifier {
    val colors = MaterialTheme.colorScheme
    val brush = remember(colors.primary, colors.secondary, colors.surfaceContainerHigh) {
        Brush.horizontalGradient(
            listOf(
                colors.primary.copy(alpha = 0.20f),
                colors.secondary.copy(alpha = 0.12f),
                colors.surfaceContainerHigh.copy(alpha = 0.94f)
            )
        )
    }
    return this.background(brush)
}
