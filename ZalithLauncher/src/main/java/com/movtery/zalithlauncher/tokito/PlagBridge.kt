/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import java.io.File
import kotlin.concurrent.thread

private const val TAG = "PlagBridge"

/**
 * Talks with the Plag Client mod through two small files in the game folder: the mod writes what the player asked in its
 * menu (stable FPS on or off, record the stutters) and the launcher writes back the theme and the state of both.
 */
object PlagBridge {
    private const val REQUEST = "plag_bridge_request.txt"
    private const val STATUS = "plag_bridge_status.txt"

    @Volatile
    private var gameDir: File? = null
    private var worker: Thread? = null

    /** Called when the game starts, in the process of the game */
    @Synchronized
    fun start(dir: File) {
        gameDir = dir
        //a request of an old session is not repeated
        File(dir, REQUEST).delete()
        writeStatus(dir)
        if (worker?.isAlive == true) return
        worker = thread(name = "plag-bridge", isDaemon = true) {
            while (true) {
                Thread.sleep(1000L)
                val current = gameDir ?: continue
                runCatching { step(current) }
                    .onFailure { Logger.warning(TAG, "Could not talk to the mod", it) }
            }
        }
    }

    private fun step(dir: File) {
        val request = File(dir, REQUEST)
        if (request.isFile) {
            val lines = request.readLines()
            request.delete()
            lines.forEach { line ->
                when (line.trim()) {
                    "fpsStable=true" -> AllSettings.perfFpsStable.save(true)
                    "fpsStable=false" -> AllSettings.perfFpsStable.save(false)
                    "record" -> if (AntiStutter.available) AntiStutter.startRecording()
                }
            }
        }
        writeStatus(dir)
    }

    private fun writeStatus(dir: File) {
        val recording = if (AntiStutter.phase == AntiStutter.Phase.RECORDING) {
            "${AntiStutter.round}/${AntiStutter.rounds}"
        } else {
            ""
        }
        val text = "theme=${AllSettings.launcherStyle.getValue().name}\n" +
            "fpsStable=${AllSettings.perfFpsStable.getValue()}\n" +
            "recording=$recording\n"
        val file = File(dir, STATUS)
        if (!file.isFile || file.readText() != text) file.writeText(text)
    }
}
