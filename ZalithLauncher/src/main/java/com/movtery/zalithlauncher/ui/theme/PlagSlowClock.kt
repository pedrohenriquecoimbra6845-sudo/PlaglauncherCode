/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 * Modifications Copyright (C) 2026 Plag Launcher contributors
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

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.movtery.zalithlauncher.tokito.TokitoPerf
import kotlinx.coroutines.delay

/*
 * Plag Launcher: the slow clock.
 *
 * Everything that moves by itself on the launcher (the gradient of the Plag Colors, the lines of the floor of the home,
 * the pulse of the festival title, the skeletons that wait for a list, the bars of the equalizer) share one clock.
 * It follows Android's display frame callbacks (60/90/120/144 Hz as supported) while the launcher is visible and sleeps when the activity is not resumed. Drawing reads the
 * clock in the draw phase, so moving borders do not recompose their card contents.
 */

/** A clock that never moves: what the decorations read where there is no theme to provide the real one */
private val StillClock: State<Long> = mutableLongStateOf(0L)

/** The clock of the decorations: the time (ms) of its last tick. The theme provides it. */
val LocalPlagClock = staticCompositionLocalOf<State<Long>> { StillClock }

/**
 * Creates the slow clock. Only the theme needs to call it (one for the whole launcher). It ticks while the screen is on
 * (the state of the activity is "resumed") and sleeps otherwise.
 */
@Composable
fun rememberPlagClock(): State<Long> {
    val owner = LocalLifecycleOwner.current
    val clock = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                //r0.1.8: while the game is just being played nothing reads the clock, so it does not tick (every write wakes
                //up the main thread of the game screen, which also carries the game picture)
                if (TokitoPerf.gameplayUi) {
                    delay(250L)
                    continue
                }
                withFrameNanos { frameTimeNanos ->
                    if (!TokitoPerf.gameplayUi) {
                        clock.longValue = frameTimeNanos / 1_000_000L
                    }
                }
            }
        }
    }
    return clock
}

/** One step of the clock that the decorations read: about 30 a second */
const val PLAG_CLOCK_STEP_MS = 33L

/**
 * r0.2.5: the same clock in steps of [stepMs]. What reads it while drawing is drawn again only when the step changes (about 30
 * times a second) and not at every frame of a 90 or 120 Hz screen. The slow gradients and pulses move a few degrees per second,
 * so they look the same, with a fraction of the drawing and of the gradient brushes that are made on a weak phone.
 */
@Composable
fun State<Long>.steppedBy(stepMs: Long = PLAG_CLOCK_STEP_MS): State<Long> =
    remember(this, stepMs) { derivedStateOf { (value / stepMs) * stepMs } }

/** Where a loop of [periodMs] is now, from 0 to 1 (and back to 0). Read it inside a draw scope or a graphics layer. */
fun State<Long>.loop(periodMs: Int): Float = (value % periodMs).toFloat() / periodMs

/** The same loop, but going and coming back: 0, up to 1 in the middle of the period, and down to 0 */
fun State<Long>.pingPong(periodMs: Int): Float {
    val t = loop(periodMs)
    return if (t < 0.5f) t * 2f else (1f - t) * 2f
}
