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
 * How much the player played on this phone: the seconds with the game open and the days with at least one minute, in
 * total and for each account (the account that was selected when the game opened). It counts from the version that
 * brought it; what was played before is not known.
 */
object PlagPlayTime {
    private const val ID = "plag_playtime"
    private const val SECONDS = "seconds"
    private const val DAY = "day_"
    private const val ACCOUNT_SECONDS = "acc_"
    private const val ACCOUNT_DAY = "accday_"
    private const val MIGRATED = "migrated_accounts"
    private const val LAST = "last_"
    private var worker: Thread? = null

    private fun store(): MMKV = MMKV.mmkvWithID(ID, MMKV.MULTI_PROCESS_MODE)

    private fun today(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    /**
     * Called when the game starts, in the process of the game: it counts while that process lives.
     * @param accountId the unique id of the account that is selected (null when there is none)
     */
    @Synchronized
    fun start(accountId: String?) {
        if (worker?.isAlive == true) return
        val account = accountId?.takeIf { it.isNotBlank() }
        runCatching { migrate(account) }
        if (account != null) runCatching { store().encode(LAST + account, System.currentTimeMillis()) }
        worker = thread(name = "plag-playtime", isDaemon = true) {
            while (true) {
                Thread.sleep(60_000L)
                runCatching {
                    val store = store()
                    val day = today()
                    store.encode(SECONDS, store.decodeLong(SECONDS, 0L) + 60L)
                    store.encode(DAY + day, true)
                    if (account != null) {
                        store.encode(ACCOUNT_SECONDS + account, store.decodeLong(ACCOUNT_SECONDS + account, 0L) + 60L)
                        store.encode("$ACCOUNT_DAY${account}_$day", true)
                        store.encode(LAST + account, System.currentTimeMillis())
                    }
                }
            }
        }
    }

    /** What was counted before the accounts were told apart belongs to the account that plays now (once) */
    private fun migrate(account: String?) {
        if (account == null) return
        val store = store()
        if (store.decodeBool(MIGRATED, false)) return
        store.encode(ACCOUNT_SECONDS + account, store.decodeLong(SECONDS, 0L))
        store.allKeys()?.filter { it.startsWith(DAY) }?.forEach { key ->
            store.encode("$ACCOUNT_DAY${account}_${key.removePrefix(DAY)}", true)
        }
        store.encode(MIGRATED, true)
    }

    fun totalSeconds(): Long = runCatching { store().decodeLong(SECONDS, 0L) }.getOrDefault(0L)

    fun days(): Int = runCatching { store().allKeys()?.count { it.startsWith(DAY) } ?: 0 }.getOrDefault(0)

    fun secondsOf(accountId: String): Long =
        runCatching { store().decodeLong(ACCOUNT_SECONDS + accountId, 0L) }.getOrDefault(0L)

    fun daysOf(accountId: String): Int =
        runCatching { store().allKeys()?.count { it.startsWith("$ACCOUNT_DAY${accountId}_") } ?: 0 }.getOrDefault(0)

    /** When the account played last (milliseconds), 0 when it never did */
    fun lastPlayed(accountId: String): Long =
        runCatching { store().decodeLong(LAST + accountId, 0L) }.getOrDefault(0L)
}
