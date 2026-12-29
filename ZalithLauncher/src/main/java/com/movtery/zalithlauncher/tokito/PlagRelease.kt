/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.ui.components.PlagRoles

/**
 * Plag Launcher: the gate of the news of the version r0.2.7 ("0.2.7 2027").
 *
 * The new things (the Rust Edition screen and its tab, the name of the edition at the top corner, the New Year layout) only
 * appear for everybody when the countdown to 2027 ends: midnight of January 1st 2027 on the clock of the phone. The
 * administrator (the account "pedznbpk") sees them before. RULE FOR EVERYONE WHO CHANGES THIS REPOSITORY (people and AIs):
 * a new visible feature of r0.2.7 must be behind [open] (or [openNow] in a composable). Fixes of bugs and performance are not
 * gated. See docs/RELEASE-GATE.md.
 *
 * It is a gate of the interface of the launcher, not a security measure: the name of an offline account can be typed by anyone.
 */
object PlagRelease {
    /** Midnight of January 1st 2027 (the same moment that releases the New Year layout) */
    fun unlockAt(): Long = PlagNewYearLayout.unlockAt

    fun released(now: Long = System.currentTimeMillis()): Boolean = now >= unlockAt()

    /** The administrator is playing with the current account */
    fun isAdmin(): Boolean = PlagRoles.isAdmin(AccountsManager.currentAccountFlow.value?.username)

    /** The news are visible: the countdown ended, or the administrator is the current account */
    fun open(): Boolean = released() || isAdmin()

    /** Only the administrator is playing (it recomposes when the current account changes) */
    @Composable
    fun adminNow(): Boolean {
        val account by AccountsManager.currentAccountFlow.collectAsState()
        return PlagRoles.isAdmin(account?.username)
    }

    /** Same as [open], and it recomposes when the current account changes */
    @Composable
    fun openNow(): Boolean {
        val account by AccountsManager.currentAccountFlow.collectAsState()
        return released() || PlagRoles.isAdmin(account?.username)
    }
}
