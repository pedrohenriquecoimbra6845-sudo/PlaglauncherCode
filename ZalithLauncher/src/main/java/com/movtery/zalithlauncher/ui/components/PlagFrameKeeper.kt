/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.movtery.zalithlauncher.tokito.TokitoPerf
import kotlinx.coroutines.delay

/** How long after the last touch the screen is still kept at its highest rate */
private const val KEEP_AFTER_TOUCH_MS = 3_000L

/**
 * Keeps the menu of the launcher drawing a new frame on EVERY refresh of the screen.
 *
 * Android only presents a new picture when something on the window changed. When a screen is still (a settings page, a list
 * that waits for the finger) the window stops producing frames, the "FPS of the menu" falls to almost nothing and a screen
 * that adapts its rate (LTPO) drops its Hz. [PlagFluid] already asks for the highest mode of the display; this keeps the
 * frames coming at that rate, so the menu stays on the Hz of the phone (60, 90, 120, 144...) and the first frame of every
 * touch or animation does not have to wake the pipeline up.
 *
 * It is one 2 dp box that redraws itself once per frame with a color that is invisible (1/255 of opacity). The clock is read
 * only in the draw phase, so nothing is recomposed and nothing else is redrawn. There is no FPS limit anywhere in it.
 * It sleeps while the game is launching, while the game itself is shown, in the Rest mode and in the Clean menu
 * (the heat of the phone does not matter).
 * It also sleeps [KEEP_AFTER_TOUCH_MS] after the last touch: redrawing an idle menu only heats the phone before the game.
 */
@Composable
fun PlagFrameKeeper(modifier: Modifier = Modifier) {
    val owner = LocalLifecycleOwner.current
    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                //with no touch for a while nothing is redrawn: less work and less heat before the game
                if (TokitoPerf.launching || TokitoPerf.gameplayUi || TokitoPerf.resting || TokitoPerf.thermalUiConstrained() ||
                    !TokitoPerf.touchedRecently(KEEP_AFTER_TOUCH_MS)
                ) {
                    delay(100L)
                    continue
                }
                withFrameNanos { frameTimeNanos -> tick.longValue = frameTimeNanos }
            }
        }
    }
    Box(
        modifier = modifier
            .size(2.dp)
            .drawBehind {
                if (tick.longValue != 0L) drawRect(color = Color.White, alpha = 0.004f)
            }
    )
}
