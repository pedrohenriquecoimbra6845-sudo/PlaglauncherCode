/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

import com.tencent.mmkv.MMKV
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * How much the player played on this phone: the seconds with the game open and the days with at least one minute.
 * It counts from the version that brought it; what was played before is not known.
 */
object PlagPlayTime {
    private const val ID = "plag_playtime"
    private const val SECONDS = "seconds"
    private const val DAY = "day_"
    private var worker: Thread? = null

    private fun store(): MMKV = MMKV.mmkvWithID(ID, MMKV.MULTI_PROCESS_MODE)

    /** Called when the game starts, in the process of the game: it counts while that process lives */
    @Synchronized
    fun start() {
        if (worker?.isAlive == true) return
        worker = thread(name = "plag-playtime", isDaemon = true) {
            while (true) {
                Thread.sleep(60_000L)
                runCatching {
                    val store = store()
                    store.encode(SECONDS, store.decodeLong(SECONDS, 0L) + 60L)
                    store.encode(DAY + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()), true)
                }
            }
        }
    }

    fun totalSeconds(): Long = runCatching { store().decodeLong(SECONDS, 0L) }.getOrDefault(0L)

    fun days(): Int = runCatching { store().allKeys()?.count { it.startsWith(DAY) } ?: 0 }.getOrDefault(0)
}
