/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * What each account chose for its cards: the card in use, the scenery, the photo and the effect of the Top card.
 * Everything is kept per account, so the choice stays after leaving, and the cards of the other players show their own choice.
 */
object PlagCardPrefs {
    private const val FILE = "plag_card"

    fun open(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun style(prefs: SharedPreferences, id: String?): String? = id?.let { prefs.getString("$it.style", null) }

    fun setStyle(prefs: SharedPreferences, id: String, key: String) {
        prefs.edit().putString("$id.style", key).apply()
    }

    fun scene(prefs: SharedPreferences, id: String?): Int = id?.let { prefs.getInt("$it.scene", 0) } ?: 0

    fun setScene(prefs: SharedPreferences, id: String, value: Int) {
        prefs.edit().putInt("$id.scene", value).apply()
    }

    fun topEffect(prefs: SharedPreferences, id: String?): Int = id?.let { prefs.getInt("$it.top", 0) } ?: 0

    fun setTopEffect(prefs: SharedPreferences, id: String, value: Int) {
        prefs.edit().putInt("$id.top", value).apply()
    }

    fun photo(prefs: SharedPreferences, id: String?): String? =
        id?.let { prefs.getString("$it.photo", null) }?.takeIf { File(it).isFile }

    /** A new photo replaces the old one (its file is deleted); null takes the photo away */
    fun setPhoto(prefs: SharedPreferences, id: String, path: String?) {
        prefs.getString("$id.photo", null)?.takeIf { it != path }?.let { runCatching { File(it).delete() } }
        prefs.edit().apply {
            if (path == null) remove("$id.photo") else putString("$id.photo", path)
        }.apply()
    }

    /** The first version kept one color and one photo for everybody: they go to the account in use */
    fun migrate(prefs: SharedPreferences, currentId: String?) {
        if (currentId == null || prefs.getBoolean("migrated", false)) return
        val edit = prefs.edit()
        if (prefs.contains("color")) edit.putInt("$currentId.scene", prefs.getInt("color", 0))
        prefs.getString("photo", null)?.let { edit.putString("$currentId.photo", it) }
        edit.remove("color").remove("photo").putBoolean("migrated", true).apply()
    }
}
