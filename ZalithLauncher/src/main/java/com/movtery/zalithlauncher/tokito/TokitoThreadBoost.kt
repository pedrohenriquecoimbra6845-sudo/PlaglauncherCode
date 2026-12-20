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

import android.os.Process
import com.movtery.zalithlauncher.game.launch.OptimizationProfile
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "TokitoThreadBoost"

/**
 * Plag Launcher: "light and fluid chunks", done with the priority of the threads of the game (no JVM argument).
 *
 * When a chunk loads, many worker threads of the game (the ones that build the chunks and generate the world) wake up at
 * the same time and take CPU time from the thread that draws the frames, so the FPS falls for a moment. Here the thread that
 * draws the game ("Render thread", "Client thread" in old versions) and the one of the single player world ("Server thread")
 * get a higher priority, and the workers get a slightly lower one. The workers are never sent to the background group of
 * Android (that would move them to the slow cores and the chunks would take forever): they only go a few steps behind.
 *
 * It is a hint to the scheduler of Android, not a promise: on a phone with free cores it changes little, and on a weak
 * phone the chunks may appear a little later. It runs while the game runs, only when the strong optimization or the switch
 * "Light and fluid chunks" is on, and it puts everything back when it is turned off.
 */
object TokitoThreadBoost {
    /**
     * Keep the render thread at Android's normal display priority, not URGENT_DISPLAY.
     * URGENT_DISPLAY can starve chunk workers and other game threads on small-core devices,
     * creating worse frame-time spikes even when the average FPS looks higher.
     */
    private const val RENDER_PRIORITY = Process.THREAD_PRIORITY_DISPLAY
    // Give the integrated/dedicated client-side server a small scheduling nudge for world and chunk work.
    // Render remains higher; chunk workers stay at normal priority so they are not starved.
    private const val SERVER_PRIORITY = Process.THREAD_PRIORITY_DEFAULT - 1
    // Keep chunk builders at normal priority instead of putting them behind
    // the server and other game workers. This avoids delaying chunk completion
    // on devices with limited CPU headroom, without promoting them to display priority.
    private const val WORKER_PRIORITY = Process.THREAD_PRIORITY_DEFAULT
    // Recheck periodically so newly-created chunk workers are picked up without
    // continuously polling /proc during gameplay.
    private const val SCAN_EVERY_MS = 2000L

    private data class PriorityChange(
        val original: Int,
        val applied: Int
    )

    private val lock = Any()
    @Volatile
    private var foreground = true
    /** TID -> exact priority before this helper changed it. */
    private val changed = HashMap<Int, PriorityChange>()

    fun setForeground(value: Boolean) {
        foreground = value
        if (!value) restore()
    }

    fun launchIn(scope: CoroutineScope): Job = scope.launch(Dispatchers.Default) {
        try {
            while (isActive) {
                if (foreground && OptimizationProfile.lightChunks()) scan() else restore()
                delay(SCAN_EVERY_MS)
            }
        } finally {
            restore()
        }
    }

    private fun priorityFor(name: String): Int? = when {
        name == "Render thread" || name == "Client thread" -> RENDER_PRIORITY
        name == "Server thread" -> SERVER_PRIORITY
        name.startsWith("Worker-Main") ||
            name.startsWith("Chunk Batcher") ||
            name.contains("Chunk Build", ignoreCase = true) ||
            name.contains("Chunk Render", ignoreCase = true) ||
            name.contains("Chunk Worker", ignoreCase = true) ||
            name.contains("Chunk-Worker", ignoreCase = true) ||
            name.contains("Chunk Builder", ignoreCase = true) -> WORKER_PRIORITY
        else -> null
    }

    private fun scan() = synchronized(lock) {
        val alive = HashSet<Int>()
        runCatching {
            File("/proc/self/task").listFiles()?.forEach { dir ->
                val tid = dir.name.toIntOrNull() ?: return@forEach
                alive.add(tid)
                val name = runCatching { File(dir, "comm").readText().trim() }.getOrDefault("")
                val wanted = priorityFor(name) ?: return@forEach
                val previous = changed[tid]
                if (previous?.applied == wanted) return@forEach

                try {
                    // Preserve the real starting value; never record a failed change.
                    val original = previous?.original ?: Process.getThreadPriority(tid)
                    Process.setThreadPriority(tid, wanted)
                    changed[tid] = PriorityChange(original, wanted)
                } catch (e: Exception) {
                    if (previous == null) changed.remove(tid)
                    Logger.warning(TAG, "Thread \"$name\" ($tid): priority $wanted was refused", e)
                }
            }
        }
        // Restore threads that are still alive but no longer match a managed game role.
        // This also prevents a reused/renamed thread from keeping an old priority.
        val stale = changed.keys.filter { tid ->
            if (tid !in alive) return@filter true
            val name = runCatching { File("/proc/self/task/$tid/comm").readText().trim() }.getOrDefault("")
            priorityFor(name) == null
        }
        stale.forEach { tid ->
            val previous = changed.remove(tid) ?: return@forEach
            runCatching { Process.setThreadPriority(tid, previous.original) }
        }
    }

    /** Restore each thread's exact priority from before this helper changed it. */
    fun restore() = synchronized(lock) {
        changed.forEach { (tid, change) ->
            try {
                Process.setThreadPriority(tid, change.original)
            } catch (_: Exception) {
                // The thread has ended.
            }
        }
        changed.clear()
    }
}
