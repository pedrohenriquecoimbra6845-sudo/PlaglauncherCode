/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.tokito

import android.content.Context
import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import com.movtery.zalithlauncher.setting.AllSettings

/**
 * Plag Launcher: Summer mode, to cool the phone as much as the software can.
 *
 * What really makes a phone hot is the screen (brightness and refresh rate) and the work that the launcher keeps doing for
 * nothing. So, while it is on:
 * - the screen brightness is held at a low level (never above what the player already uses, and never above [BRIGHTNESS_CAP]);
 * - the menu stops its effects and the frame that the menu draws on every refresh (see [TokitoPerf.cleanMenu]), and the window
 *   goes back to the refresh rate that Android chooses by itself;
 * - the game asks Android for the steady clock (sustained performance mode).
 *
 * It does NOT limit the FPS of the game: a software switch cannot make a phone cold without costing performance somewhere, so
 * the clock is the only thing that can lower the peak. The player can turn it off at any moment.
 */
object TokitoSummer {
    /** Highest brightness (0..1) that the screen gets while the mode is on */
    const val BRIGHTNESS_CAP = 0.35f

    fun on(): Boolean = AllSettings.plagSummerMode.state

    fun toggle() {
        AllSettings.plagSummerMode.save(!AllSettings.plagSummerMode.state)
    }

    /** The brightness to hold: the one of the system settings, but never above [BRIGHTNESS_CAP] */
    fun brightnessFor(context: Context): Float {
        val system = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(BRIGHTNESS_CAP)
        return system.coerceIn(0.04f, BRIGHTNESS_CAP)
    }

    fun applyBrightness(window: Window, context: Context) {
        runCatching {
            val lp = window.attributes
            lp.screenBrightness = brightnessFor(context)
            window.attributes = lp
        }
    }

    fun clearBrightness(window: Window) {
        runCatching {
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }
}
