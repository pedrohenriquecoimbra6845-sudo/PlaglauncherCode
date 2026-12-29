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

package com.movtery.zalithlauncher.tokito

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

/**
 * Scheduling-neutral mode for mobile gameplay.
 *
 * The former implementation periodically walked /proc and raised the Minecraft
 * render thread to DISPLAY priority. On Android this competes with the system
 * compositor and can make chunk/server work arrive in bursts. Leave all game
 * threads at their Android/JVM defaults; the OS scheduler has the full topology.
 */
object TokitoThreadBoost {
    fun setForeground(value: Boolean) = Unit

    fun launchIn(scope: CoroutineScope): Job = scope.launch {
        // Keep the existing lifecycle contract without scanning /proc or changing priorities.
        awaitCancellation()
    }

    fun restore() = Unit
}
