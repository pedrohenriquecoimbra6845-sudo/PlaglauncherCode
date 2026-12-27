/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

/**
 * Who has the special cards of the Top: the Cherry Blossom card is only for the administrator (PedznbPK) and the Media card
 * is for creators of content (YouTubers, streamers). It is told by the nickname, from a list in the code; a real check
 * needs a server.
 */
object PlagRoles {
    private val admins = setOf("pedznbpk")
    private val creators = setOf("dubizao")

    fun isAdmin(name: String?): Boolean = name != null && name.lowercase() in admins

    /** The developer(s): they have the Top card, with the administrator */
    private val developers = setOf("pedznbpk")

    fun isDeveloper(name: String?): Boolean = name != null && name.lowercase() in developers

    /** The Top card (the effects of the sponsors): only developer and administrator */
    fun hasTopCard(name: String?): Boolean = isAdmin(name) || isDeveloper(name)

    /** The administrator also gets the Media card, to see it */
    fun isMedia(name: String?): Boolean = name != null && (name.lowercase() in creators || isAdmin(name))
}
