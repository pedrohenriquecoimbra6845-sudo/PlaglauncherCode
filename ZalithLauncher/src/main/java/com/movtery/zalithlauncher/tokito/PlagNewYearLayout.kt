/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.movtery.zalithlauncher.setting.AllSettings
import java.util.Calendar

/**
 * Plag Launcher: the New Year layout. It is only released when the countdown to 2027 ends (midnight of January 1st on the
 * clock of the phone). It is a layer over the layout that the player chose: a glow that rises from the bottom, in a color
 * that the player picks, glowing edges on the launcher buttons (some of them with other gradients) and, on very few buttons,
 * small fireworks. It never touches the game (only the screens of the launcher) and nothing in it waits or limits frames.
 */
object PlagNewYearLayout {
    /** Midnight of January 1st 2027 on the clock of the phone */
    val unlockAt: Long by lazy {
        Calendar.getInstance().apply {
            clear()
            set(2027, Calendar.JANUARY, 1, 0, 0, 0)
        }.timeInMillis
    }

    /** Released: the countdown ended (for everybody) or the administrator (account "pedznbpk") is playing */
    fun unlocked(now: Long = System.currentTimeMillis()): Boolean = PlagRelease.released(now) || PlagRelease.isAdmin()

    /** The layout is on: it is one of the layouts of the list ("Ano Novo"), it is released AND the player chose it */
    fun enabled(): Boolean =
        AllSettings.launcherStyle.state == com.movtery.zalithlauncher.ui.theme.LauncherStyle.NEWYEAR && unlocked()

    /** Clock of the animations (ms), moved by the glow layer while the layout is on; the buttons read it only when they draw */
    var timeMs by mutableLongStateOf(0L)

    /** The glow color that the player picked (hue 0..360) */
    fun glow(): Color = Color.hsv(AllSettings.plagNyHue.state.coerceIn(0, 360).toFloat() % 360f, 0.85f, 1f)

    /** The second color of the gradient of the glow: next to the first in the color wheel */
    fun glow2(): Color = Color.hsv((AllSettings.plagNyHue.state + 55).coerceAtLeast(0).toFloat() % 360f, 0.7f, 1f)

    /** Some buttons glow in the color of the player; the others get their own gradient (picked by where the button is in the screen) */
    fun palette(keyHash: Int): Pair<Color, Color> = when (Math.floorMod(keyHash, 6)) {
        2 -> Color(0xFFFFD54A) to Color(0xFFFF7A1A)
        3 -> Color(0xFFFF4FD8) to Color(0xFF7B5CFF)
        4 -> Color(0xFF3DF0FF) to Color(0xFF7CFF6B)
        else -> glow() to glow2()
    }

    /** About two buttons in five have a light that rises inside them (the others only have the glowing edge) */
    fun risesUp(keyHash: Int): Boolean = Math.floorMod(keyHash * 13 + 3, 5) < 2

    /** Only very few buttons throw fireworks (about one in nineteen) */
    fun hasFireworks(keyHash: Int): Boolean = Math.floorMod(keyHash * 31 + 7, 19) == 0
}
