/*
 * Tokito Launcher
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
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

import com.movtery.zalithlauncher.game.launch.MCOptions
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import java.io.File

private const val TAG = "TokitoUncap"

/**
 * Plag Launcher: what the SpeedCap switch (Performance category, and "Modo de quadros em alta frequência" of the
 * Mobilador category) really does.
 *
 * The launcher itself puts no limit on the FPS. The game does: its "Max Framerate" slider (the default is 120) and its own
 * vertical sync. With the SpeedCap on, these two options of the game are lifted when the game opens:
 *
 * - `maxFps` goes to 260, the value that every version of the game shows as "Unlimited";
 * - `enableVsync` goes to `false`.
 *
 * The values that were there before are saved in the game folder ([BACKUP]) and put back when the switch is turned off
 * (at the next start of the game), unless the player changed that option in the game after the launcher wrote it: what the
 * player chose by hand is never overwritten on the way back. It never throws: a failure here must not stop the game from opening.
 *
 * With or without the SpeedCap, the game (1.21.2 and newer) is told to limit the FPS only while it is minimized, never
 * because it thinks that the player is away. Older versions do not have this option.
 */
object TokitoUncap {
    private const val BACKUP = "tokito_uncap_backup.txt"
    private const val ABSENT = "~absent~"

    /** The options that the SpeedCap writes, and the value of each while it is on */
    private val LIFTED = linkedMapOf(
        "maxFps" to "260",
        "enableVsync" to "false"
    )

    /** Called when the game starts, before the options are saved (see [TokitoPerf.applyGameOptions]). */
    fun applyToOptions(version: Version) {
        runCatching { PlagBridge.start(version.getGameDir()) }
            .onFailure { Logger.warning(TAG, "Could not start the bridge to the mod", it) }
        runCatching { MCOptions.set("inactivityFpsLimit", "\"minimized\"") }
            .onFailure { Logger.warning(TAG, "Could not set the inactivity limit of the game", it) }
        runCatching { applyInternal(version) }
            .onFailure { Logger.warning(TAG, "Could not apply the SpeedCap to the options of the game", it) }
    }

    private fun applyInternal(version: Version) {
        val gameDir = runCatching { version.getGameDir() }.getOrNull() ?: return
        val backupFile = File(gameDir, BACKUP)
        val saved = readBackup(backupFile)

        //SpeedCap and the Max FPS mode both mean "no FPS limit", so both lift the limit in the options of the game
        if (AllSettings.perfSpeedCap.getValue() || AllSettings.perfMaxFpsMode.getValue()) {
            val result = linkedMapOf<String, Pair<String, String>>()
            LIFTED.forEach { (key, applied) ->
                val current = MCOptions.get(key)
                val before = saved[key]
                //what was there before the SpeedCap: the saved value while the option is still the one that was written;
                //if the player changed it in the game meanwhile, that choice is the one to bring back later
                val original = if (before != null && current == before.second) before.first else current ?: ABSENT
                if (current != applied) MCOptions.set(key, applied)
                result[key] = original to applied
            }
            writeBackup(backupFile, result)
            Logger.info(TAG, "SpeedCap on: Max Framerate unlimited and the vertical sync of the game off")
        } else if (saved.isNotEmpty()) {
            saved.forEach { (key, pair) ->
                val (original, applied) = pair
                //an option that the player changed in the game after that is left as the player chose
                if (MCOptions.get(key) != applied) return@forEach
                if (original == ABSENT) MCOptions.remove(key) else MCOptions.set(key, original)
            }
            backupFile.delete()
            Logger.info(TAG, "SpeedCap off: the options of the game are back to what they were")
        }
    }

    private fun readBackup(file: File): Map<String, Pair<String, String>> {
        if (!file.exists()) return emptyMap()
        return runCatching {
            file.readLines().mapNotNull { line ->
                val parts = line.split('\t', limit = 3)
                if (parts.size == 3) parts[0] to (parts[1] to parts[2]) else null
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun writeBackup(file: File, values: Map<String, Pair<String, String>>) {
        runCatching {
            file.writeText(values.entries.joinToString("\n") { (key, pair) -> "$key\t${pair.first}\t${pair.second}" })
        }.onFailure { Logger.warning(TAG, "Could not write the backup of the SpeedCap", it) }
    }
}
