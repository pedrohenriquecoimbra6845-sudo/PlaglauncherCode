/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: Plag's line to the running game. The game writes files/control.json (a local port and a token, readable by this
 * app only) and answers one JSON line per command line, e.g. "options-set fov 90".
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.Writer
import java.net.InetSocketAddress
import java.net.Socket

internal object PlagRustControl {
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: Writer? = null

    @Synchronized
    fun close() {
        runCatching { socket?.close() }
        socket = null
        reader = null
        writer = null
    }

    private fun connect(context: Context): Boolean {
        val info = JSONObject(File(context.filesDir, "control.json").readText())
        val port = info.getInt("port")
        val token = info.getString("token")
        val created = Socket()
        created.connect(InetSocketAddress("127.0.0.1", port), 1500)
        created.soTimeout = 4000
        created.tcpNoDelay = true
        val out = created.getOutputStream().bufferedWriter()
        val input = created.getInputStream().bufferedReader()
        out.write("auth $token\n")
        out.flush()
        val reply = input.readLine()
        if (reply == null || !reply.contains("\"ok\"")) {
            runCatching { created.close() }
            return false
        }
        socket = created
        reader = input
        writer = out
        return true
    }

    /** Sends one command line and returns the game's JSON answer, or null when the game does not answer */
    @Synchronized
    fun request(context: Context, line: String): JSONObject? {
        return try {
            if (socket?.isClosed != false && !connect(context)) return null
            val out = writer ?: return null
            out.write(line + "\n")
            out.flush()
            val reply = reader?.readLine()
            if (reply == null) {
                close()
                null
            } else {
                JSONObject(reply)
            }
        } catch (e: Exception) {
            close()
            null
        }
    }
}
