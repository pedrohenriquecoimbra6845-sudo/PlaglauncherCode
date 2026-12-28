/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

import java.util.Locale

/**
 * Plag Launcher: the password of an offline account (the classic kind, not TokiAuth).
 *
 * It protects a nickname that was already used: when someone adds an offline account with that nickname, or opens it in
 * the list, the password is asked (once each time the launcher starts). It is never asked when the game is launched
 * with the account in use. The password is never saved, only a salted PBKDF2 hash (the same store of [TokiAuthPasswords], with the nickname under "offline:").
 *
 * Honest limit: an offline account has no login on any server, so this protects the nickname inside the launcher (on
 * this device, and on other devices only through the online server of the Plag, when it is on). Someone who modifies
 * the app (it is open source) or deletes its data can still use the same nickname in the game.
 */
object PlagOfflineLock {
    const val MIN_LENGTH = TokiAuthPasswords.MIN_LENGTH
    const val MAX_LENGTH = TokiAuthPasswords.MAX_LENGTH

    /** The result of a try: right, wrong, or too many tries (wait) */
    enum class Check { OK, WRONG, WAIT }

    private const val MAX_FAILS = 5
    private const val WAIT_MS = 30_000L

    fun lockName(userName: String) = "offline:" + userName.trim().lowercase(Locale.ROOT)

    private var pending: Pair<String, String>? = null
    private val fails = HashMap<String, Int>()
    private val blockedUntil = HashMap<String, Long>()

    fun isValidPassword(password: String): Boolean = TokiAuthPasswords.isValidPassword(password)

    fun has(userName: String): Boolean = TokiAuthPasswords.has(lockName(userName))

    /** True when the nickname has a password that was not typed yet since the launcher started */
    fun needsUnlock(userName: String): Boolean = TokiAuthPasswords.needsUnlock(lockName(userName))

    /** The password typed in the window that adds the account; it is saved when the account is created */
    @Synchronized
    fun stage(userName: String, password: String) {
        pending = userName.trim().lowercase(Locale.ROOT) to password
    }

    @Synchronized
    fun clearStaged() {
        pending = null
    }

    /** Saves the staged password of [userName], if there is one */
    @Synchronized
    fun commitStaged(userName: String): Boolean {
        val staged = pending ?: return false
        pending = null
        if (staged.first != userName.trim().lowercase(Locale.ROOT)) return false
        return set(userName, staged.second)
    }

    fun set(userName: String, password: String): Boolean {
        val ok = TokiAuthPasswords.set(lockName(userName), password)
        //the nickname is protected on the online server too (when the player accepted the Top online)
        if (ok) PlagTopOnline.onPasswordSet(userName, password)
        return ok
    }

    fun remove(userName: String) {
        PlagTopOnline.onPasswordRemoved(userName)
        TokiAuthPasswords.remove(lockName(userName))
    }

    /** Seconds to wait after too many wrong tries (0 when it can try) */
    @Synchronized
    fun waitSeconds(userName: String): Int {
        val until = blockedUntil[lockName(userName)] ?: return 0
        val left = until - System.currentTimeMillis()
        return if (left > 0) ((left + 999) / 1000).toInt() else 0
    }

    /** Checks the password of the nickname; after 5 wrong tries it makes the player wait 30 seconds */
    @Synchronized
    fun check(userName: String, password: String): Check {
        val key = lockName(userName)
        if (waitSeconds(userName) > 0) return Check.WAIT
        if (!has(userName) || TokiAuthPasswords.unlock(key, password)) {
            fails.remove(key)
            blockedUntil.remove(key)
            if (has(userName)) PlagTopOnline.learnProof(userName, password)
            return Check.OK
        }
        val count = (fails[key] ?: 0) + 1
        return if (count >= MAX_FAILS) {
            fails.remove(key)
            blockedUntil[key] = System.currentTimeMillis() + WAIT_MS
            Check.WAIT
        } else {
            fails[key] = count
            Check.WRONG
        }
    }
}
