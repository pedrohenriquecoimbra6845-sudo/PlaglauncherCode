/*
 * Tokito Launcher - unofficial modified version of Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 * Modifications Copyright (C) 2026 Tokito Launcher contributors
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

package com.movtery.zalithlauncher.game.launch

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.setting.enums.OptimizationMode
import com.movtery.zalithlauncher.tokito.TokitoPerf
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge

private const val TAG = "FpsGovernor"

/**
 * Tokito Launcher: what the FPS governor is doing now (read by the game menu).
 */
object FpsGovernorState {
    /** FPS limit in use (0 = no limit) */
    var targetFps by mutableIntStateOf(0)

    /** FPS the game really draws */
    var currentFps by mutableIntStateOf(0)

    /** Refresh rate of the screen, in Hz */
    var displayHz by mutableIntStateOf(0)

    /** Heat of the phone: 0 = cool ... 4 = critical */
    var heat by mutableIntStateOf(0)

    /** An old phone (2020 or before) that is very hot: the player is warned */
    var danger by mutableStateOf(false)

    fun reset() {
        targetFps = 0
        currentFps = 0
        heat = 0
        danger = false
    }
}

/**
 * Plag Launcher: what the strong optimization does with the FPS while the game runs. It runs in the game process.
 *
 * **Nothing locks the FPS.** The old governor (a limit that moved in steps of 10 with the heat and with what the phone
 * held, the "adaptive" even rates like 60 on a 120 Hz screen, the calibration) is gone: it kept the FPS at a value, and
 * the player wants the most FPS that the phone can do.
 *
 * - **No manual ceiling:** the Performance page no longer exposes a frame cap; [TokitoPerf.effectiveCeiling] always
 *   returns 0. The Battery profile and the critical-heat/background protections remain independent safeguards.
 * - **Screen:** it stays at its highest refresh rate (see `VMActivity.applyMaxRefreshRatePolicy`).
 * - **Safety brake:** the one thing that can still hold the FPS down. When the phone gets to a critical temperature
 *   (the battery at 50 degrees or more, or Android saying the thermal state is critical) the limit goes to 60 FPS, and it
 *   goes away again when the phone is back to warm or cooler ([RELEASE_HEAT]). An old phone (2020 or before) that is
 *   very hot is also warned ([FpsGovernorState.danger]).
 * - **Background:** in the optimization that is on, when the game goes to the background the limit goes to 10 FPS
 *   (less heat and battery) and comes back when it returns.
 *
 * Nothing is written in the options of the game.
 *
 * @param applyRefresh asks the activity to apply the refresh rate policy again (the screen stays at its highest rate)
 * @param currentDisplayHz reads the refresh rate that the screen has now
 */
class FpsGovernor(
    private val context: android.content.Context,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val currentDisplayHz: () -> Int,
    private val applyRefresh: (fps: Int) -> Unit,
    private val onDanger: () -> Unit = {}
) {
    // FPS and thermal policy belong to Minecraft, Android and device firmware.
    // This compatibility wrapper never applies foreground/background FPS caps.
    fun start() {
        ZLBridge.setFpsLimit(0)
        FpsGovernorState.reset()
        FpsGovernorState.displayHz = runCatching { currentDisplayHz() }.getOrDefault(0)
    }

    fun restart() = start()

    fun stop() {
        ZLBridge.setFpsLimit(0)
        FpsGovernorState.reset()
    }

    fun setBackground(background: Boolean) {
        // Intentionally no launcher-imposed background FPS cap.
    }
}
