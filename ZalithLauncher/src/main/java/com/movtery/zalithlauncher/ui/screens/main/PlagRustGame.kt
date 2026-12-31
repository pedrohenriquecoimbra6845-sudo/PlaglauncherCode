/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: installs the game files (downloaded from Mojang, prepared on the phone by the engine library) with Plag's own
 * progress, and opens the game straight from the Plag account. Nothing of the engine's own launcher screen is shown.
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.system.Os
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isAuthServerAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.isNoLoginRequired
import com.movtery.zalithlauncher.utils.network.isNetworkAvailable
import dev.horizon.android.PlagBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Where the installation of the game files is */
internal data class RustInstallUi(
    val running: Boolean = false,
    val stage: Int = 0,
    val done: Long = 0L,
    val total: Long = 0L,
    val error: String? = null
)

internal object PlagRustGame {
    val install = MutableStateFlow(RustInstallUi())
    val ready = MutableStateFlow(false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var libraryLoaded = false

    private fun home(context: Context): File = context.filesDir

    /** Loads the engine library; null when it worked */
    private fun load(): String? {
        if (libraryLoaded) return null
        return try {
            System.loadLibrary("horizon_android")
            libraryLoaded = true
            null
        } catch (e: UnsatisfiedLinkError) {
            "O Minecraft Rust Edition ainda não está dentro deste APK."
        }
    }

    /** Looks again whether the game files are already on the phone */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            ready.value = load() == null &&
                runCatching { PlagBridge.nativeReady(home(app).absolutePath) }.getOrDefault(false)
        }
    }

    /** The engine reads its tables from files/engine-data.zip: copy it out of the APK when the app was updated */
    private fun syncEngineData(context: Context) {
        val target = File(home(context), "engine-data.zip")
        val stamp = File(home(context), "engine-data.stamp")
        val current = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        }.getOrDefault("0")
        if (target.isFile && stamp.isFile && runCatching { stamp.readText() }.getOrNull() == current) return
        val part = File(home(context), "engine-data.partial")
        context.assets.open("engine-data.zip").use { input -> part.outputStream().use { input.copyTo(it) } }
        target.delete()
        check(part.renameTo(target)) { "Não consegui guardar os dados do jogo." }
        stamp.writeText(current)
    }

    /** Downloads and prepares the game files (first time); the progress goes to [install] */
    fun startInstall(context: Context) {
        if (install.value.running) return
        val app = context.applicationContext
        install.value = RustInstallUi(running = true)
        scope.launch {
            var message: String? = load()
            if (message == null) {
                val poll = launch {
                    while (isActive) {
                        val parts = runCatching { PlagBridge.nativeProgress().split(",") }.getOrNull()
                        if (parts != null && parts.size == 3) {
                            install.value = install.value.copy(
                                stage = parts[0].toIntOrNull() ?: 0,
                                done = parts[1].toLongOrNull() ?: 0L,
                                total = parts[2].toLongOrNull() ?: 0L
                            )
                        }
                        delay(400)
                    }
                }
                message = try {
                    syncEngineData(app)
                    val text: String? = PlagBridge.nativeInstall(home(app).absolutePath, app.cacheDir.absolutePath)
                    if (text.isNullOrEmpty()) null else text
                } catch (e: UnsatisfiedLinkError) {
                    "Este APK ainda tem o motor antigo do Minecraft Rust. Espere o APK novo, que sai quando o GitHub terminar de montar o motor."
                } catch (e: Throwable) {
                    e.message ?: "A instalação falhou."
                }
                poll.cancel()
            }
            ready.value = message == null &&
                runCatching { PlagBridge.nativeReady(home(app).absolutePath) }.getOrDefault(false)
            install.value = RustInstallUi(running = false, error = message)
        }
    }

    /** The game's own stop message, if it could not start the last time */
    fun lastGameError(context: Context): String? =
        runCatching { File(home(context), "android-error.txt").takeIf { it.isFile }?.readText()?.trim() }
            .getOrNull()?.takeIf { it.isNotEmpty() }

    /**
     * Opens the game inside Plag with the account chosen in Plag. Microsoft and Ely.by accounts go in with a session file the game
     * reads once and deletes; offline accounts go in with the name only. [onResult] gets null when the game opened.
     */
    fun play(context: Context, account: Account?, onResult: (String?) -> Unit) {
        val app = context.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        if (account == null || account.isNoLoginRequired() || !isNetworkAvailable(app) || !AccountsManager.isLaunchCheckNeeded(account)) {
            open(app, account, onResult)
            return
        }
        AccountsManager.performLogin(
            context = app,
            account = account,
            onSuccess = { fresh, _ ->
                AccountsManager.markSessionValidated(fresh)
                AccountsManager.suspendSaveAccount(fresh)
                withContext(Dispatchers.Main) { open(app, fresh, onResult) }
            },
            onFailed = { error ->
                mainHandler.post { onResult("Não consegui entrar na conta: ${error.message ?: "erro"}") }
            }
        )
    }

    private fun open(context: Context, account: Account?, onResult: (String?) -> Unit) {
        try {
            val dir = home(context)
            File(dir, "android-error.txt").delete()
            val ely = account != null && account.isAuthServerAccount() && (account.otherBaseUrl ?: "").contains("ely.by", ignoreCase = true)
            val session = if (account != null && (account.isMicrosoftAccount() || ely)) writeSession(context, account, ely) else null
            val request = JSONObject()
                .put("name", (account?.username ?: "Player").take(16))
                .put("server", "")
            session?.let { request.put("session", it) }
            val part = File(dir, "plag-launch.partial")
            part.writeText(request.toString())
            val target = File(dir, "plag-launch.json")
            target.delete()
            check(part.renameTo(target)) { "Não consegui preparar a entrada no jogo." }
            context.startActivity(
                Intent().setClassName(context.packageName, "dev.horizon.android.HorizonActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            onResult(null)
        } catch (e: Throwable) {
            onResult("Não consegui abrir o Minecraft Rust Edition: ${e.message ?: "erro"}")
        }
    }

    /** The session the game reads once; readable by this app only */
    private fun writeSession(context: Context, account: Account, ely: Boolean): String {
        val dir = File(home(context), "sessions").apply { mkdirs() }
        dir.listFiles()?.forEach { if (System.currentTimeMillis() - it.lastModified() > 120_000L) it.delete() }
        val file = File(dir, "session-" + UUID.randomUUID().toString().replace("-", "") + ".json")
        file.createNewFile()
        Os.chmod(file.absolutePath, 384) // 0600
        val json = JSONObject()
            .put("name", account.username.take(16))
            .put("uuid", account.profileId.replace("-", ""))
            .put("access_token", account.accessToken)
            .put("user_type", if (ely) "ely" else "msa")
        account.xUid?.let { json.put("xuid", it) }
        file.writeText(json.toString())
        return file.absolutePath
    }
}

/** What Plag shows for the stage number of the installation */
internal fun rustInstallStageLabel(stage: Int): String = when (stage) {
    0 -> "Lendo a lista da Mojang"
    1 -> "Baixando o Minecraft"
    2 -> "Extraindo os arquivos"
    3 -> "Preparando o mundo"
    4 -> "Preparando os controles"
    else -> "Finalizando"
}
