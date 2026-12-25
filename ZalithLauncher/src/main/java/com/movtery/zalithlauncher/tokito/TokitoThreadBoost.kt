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
import com.movtery.zalithlauncher.bridge.ZLBridge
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
 * phone the chunks may appear a little later. It runs while the game runs, when the strong optimization is on or the
 * AntiStutter level is 1 or more (the level also decides how far behind the loaders of chunks and particles run), and it puts
 * everything back when it is turned off.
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
    // AntiStutter levels 2 and 3: the loaders of chunks and particles run behind the render thread
    private const val LOADER_PRIORITY = Process.THREAD_PRIORITY_DEFAULT + 2
    private const val LOADER_PRIORITY_MAX = Process.THREAD_PRIORITY_DEFAULT + 6
    // Recheck periodically so newly-created chunk workers are picked up without
    // continuously polling /proc during gameplay.
    private const val SCAN_EVERY_MS = 500L

    private data class PriorityChange(
        val original: Int,
        val applied: Int
    )

    private val lock = Any()
    @Volatile
    private var foreground = true
    /** TID -> exact priority before this helper changed it. */
    private val changed = HashMap<Int, PriorityChange>()

    /**
     * TID -> name of the thread. A game has 100 or more threads and the scan runs twice a second, so reading the name of every
     * thread each time was a few hundred small file reads per second (with the MobileGlues Fix on, that weighed on the FPS).
     * A name is kept once it is a real one; the names are read again every 10 seconds (a thread can be renamed) and the names of
     * threads that ended are dropped.
     */
    private val names = HashMap<Int, String>()
    private var scans = 0

    /**
     * TID -> cores that the thread could use before this helper pinned it (bit mask). The threads that load chunks are kept on
     * the weaker cores of the phone ([slowMask]) while the stronger ones stay free for the thread that draws the frames. This is
     * the biggest help against the hitch of a chunk that loads: a priority only decides who goes first on a core, the pin keeps
     * the loaders off the core of the render thread altogether.
     */
    private val pinned = HashMap<Int, Long>()

    /**
     * Cores of the phone that are clearly slower than the strongest one, as a bit mask; 0 when the phone has only one kind of
     * core (or the kernel files cannot be read), and then nothing is pinned. Read once.
     */
    private val slowMask: Long by lazy { readSlowMask() }

    private fun readSlowMask(): Long = runCatching {
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 62)
        val freqs = LongArray(cores) { index ->
            runCatching {
                File("/sys/devices/system/cpu/cpu$index/cpufreq/cpuinfo_max_freq").readText().trim().toLong()
            }.getOrDefault(0L)
        }
        if (freqs.any { it <= 0L }) return@runCatching 0L
        val top = freqs.max()
        var mask = 0L
        var count = 0
        for (index in 0 until cores) {
            //a core under 85% of the strongest one is a "weak" core (a 2+6 phone with all cores near 2 GHz has none)
            if (freqs[index] * 100L < top * 85L) {
                mask = mask or (1L shl index)
                count++
            }
        }
        //pinning the loaders to a single core would make the chunks load far too late
        if (count >= 2) mask else 0L
    }.getOrDefault(0L)

    private fun nameOf(tid: Int): String =
        names[tid] ?: runCatching { File("/proc/self/task/$tid/comm").readText().trim() }.getOrDefault("").also { name ->
            //a thread that has not been named yet ("Thread-5") is read again at the next scan
            if (name.isNotEmpty() && !name.startsWith("Thread-")) names[tid] = name
        }

    fun setForeground(value: Boolean) {
        foreground = value
        if (!value) restore()
    }

    fun launchIn(scope: CoroutineScope): Job = scope.launch(Dispatchers.Default) {
        try {
            while (isActive) {
                if (foreground && (AntiStutter.level() >= AntiStutter.LEVEL_CAMERA || OptimizationProfile.lightChunks())) scan() else restore()
                delay(SCAN_EVERY_MS)
            }
        } finally {
            restore()
        }
    }

    /** The threads that load things: chunk builders, the workers of the world and the loaders of files */
    private fun isLoader(name: String): Boolean =
        name.startsWith("Worker-Main") ||
            name.startsWith("Chunk Batcher") ||
            name.startsWith("IO-Worker") ||
            name.startsWith("Download-") ||
            name.contains("Chunk Build", ignoreCase = true) ||
            name.contains("Chunk Render", ignoreCase = true) ||
            name.contains("Chunk Worker", ignoreCase = true) ||
            name.contains("Chunk-Worker", ignoreCase = true) ||
            name.contains("Chunk Builder", ignoreCase = true)

    /**
     * What a thread should have. [level] is the AntiStutter level (0 to 3, see [AntiStutter]) and [strong] is the strong
     * optimization profile. A level 2 and 3 loader runs a few steps behind the render thread (the nice value of a normal
     * thread is 0): it still stays in the foreground group of Android, so it is never moved to the slow cores.
     */
    private fun priorityFor(tid: Int, name: String, level: Int, strong: Boolean): Int? = when {
        tid == Process.myPid() -> if (level >= AntiStutter.LEVEL_CAMERA) Process.THREAD_PRIORITY_DISPLAY else null
        name == "RenderThread" -> if (level >= AntiStutter.LEVEL_MAX) Process.THREAD_PRIORITY_DISPLAY else null
        name == "Render thread" || name == "Client thread" ->
            if (level >= AntiStutter.LEVEL_CAMERA || strong) RENDER_PRIORITY else null
        name == "Server thread" -> if (strong) SERVER_PRIORITY else null
        isLoader(name) -> when {
            level >= AntiStutter.LEVEL_MAX -> LOADER_PRIORITY_MAX
            level >= AntiStutter.LEVEL_LOADERS -> LOADER_PRIORITY
            strong -> WORKER_PRIORITY
            else -> null
        }
        else -> null
    }

    private fun scan() = synchronized(lock) {
        val level = AntiStutter.level()
        val strong = OptimizationProfile.lightChunks()
        val alive = HashSet<Int>()
        if (++scans % 20 == 0) names.clear()
        runCatching {
            File("/proc/self/task").listFiles()?.forEach { dir ->
                val tid = dir.name.toIntOrNull() ?: return@forEach
                alive.add(tid)
                val name = nameOf(tid)
                pinLoader(tid, name, level)
                val wanted = priorityFor(tid, name, level, strong) ?: return@forEach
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
            priorityFor(tid, nameOf(tid), level, strong) == null
        }
        names.keys.retainAll(alive)
        //a thread that ended, or is no longer a loader, gives its cores back
        pinned.keys.filter { tid -> tid !in alive || !isLoader(nameOf(tid)) || level < AntiStutter.LEVEL_LOADERS }
            .forEach { tid -> unpin(tid) }
        stale.forEach { tid ->
            val previous = changed.remove(tid) ?: return@forEach
            runCatching { Process.setThreadPriority(tid, previous.original) }
        }
    }

    /** Keeps a loader of chunks on the weaker cores (the level 2 and 3 of the AntiStutter) */
    private fun pinLoader(tid: Int, name: String, level: Int) {
        val mask = slowMask
        if (mask == 0L || level < AntiStutter.LEVEL_LOADERS || !isLoader(name) || tid in pinned) return
        // "Download-" threads are about the network: leave them alone
        if (name.startsWith("Download-")) return
        runCatching {
            val before = ZLBridge.getThreadCpuMask(tid)
            if (before == 0L) return
            //already inside the weak cores (a phone that pins the process by itself): nothing to do
            if (before and mask.inv() == 0L) return
            if (ZLBridge.setThreadCpuMask(tid, mask) == 0) pinned[tid] = before
        }
    }

    private fun unpin(tid: Int) {
        val before = pinned.remove(tid) ?: return
        runCatching { ZLBridge.setThreadCpuMask(tid, before) }
    }

    /** Restore each thread's exact priority from before this helper changed it. */
    fun restore() = synchronized(lock) {
        pinned.keys.toList().forEach { tid -> unpin(tid) }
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
