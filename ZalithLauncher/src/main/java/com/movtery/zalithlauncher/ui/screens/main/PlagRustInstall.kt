/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.movtery.zalithlauncher.path.DOWNLOAD_OKHTTP_CLIENT
import com.movtery.zalithlauncher.path.createRequestBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plag Launcher (Rust Edition, administrator only): downloads the APK of Minecraft Rust Edition (Torch Client, from F-Droid)
 * or of Horizon (from GitHub) inside the launcher, with a progress bar, and then opens the installer of Android.
 * The APKs are signed by their own makers/stores: Android checks that signature, the launcher does not change the file.
 */
private sealed interface ApkState {
    data object Idle : ApkState
    data class Loading(val percent: Int) : ApkState
    data class Done(val file: File) : ApkState
    data class Failed(val message: String) : ApkState
}

/** A button that downloads [url] into the folder of the launcher and then installs it. [fileName] only names the saved file. */
@Composable
internal fun RustApkDownload(label: String, url: String?, fileName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember(url) { mutableStateOf<ApkState>(ApkState.Idle) }
    var note by remember(url) { mutableStateOf<String?>(null) }

    fun start() {
        val link = url ?: return
        state = ApkState.Loading(0)
        note = null
        scope.launch {
            val result = try {
                ApkState.Done(downloadApk(context, link, fileName) { p -> state = ApkState.Loading(p) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ApkState.Failed(e.message ?: "erro desconhecido")
            }
            state = result
            if (result is ApkState.Done) note = installApk(context, result.file)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (val s = state) {
            is ApkState.Idle -> {
                if (url == null) {
                    Text("O link do APK ainda não carregou (sem internet?).", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    RustActionButton(label) { start() }
                }
            }
            is ApkState.Loading -> {
                Text(if (s.percent > 0) "Baixando... ${s.percent}%" else "Baixando...", fontSize = 12.sp)
                val bar = RoundedCornerShape(4.dp)
                Box(Modifier.fillMaxWidth().height(6.dp).clip(bar).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(
                        Modifier.fillMaxWidth(s.percent.coerceIn(2, 100) / 100f).fillMaxHeight().background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            is ApkState.Done -> {
                Text("Baixado (${s.file.length() / 1024 / 1024} MB).", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RustActionButton("Instalar") { note = installApk(context, s.file) }
                    RustActionButton("Baixar de novo") { start() }
                }
            }
            is ApkState.Failed -> {
                Text("Não consegui baixar: ${s.message}", fontSize = 12.sp)
                RustActionButton("Tentar de novo") { start() }
            }
        }
        note?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

private suspend fun downloadApk(context: Context, url: String, fileName: String, onProgress: (Int) -> Unit): File =
    withContext(Dispatchers.IO) {
        val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "plag-rust").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").let { if (it.endsWith(".apk")) it else "$it.apk" }
        val target = File(dir, safeName)
        val part = File(dir, "$safeName.part")
        DOWNLOAD_OKHTTP_CLIENT.newCall(createRequestBuilder(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("o servidor respondeu ${response.code}")
            val body = response.body ?: error("resposta vazia")
            val total = body.contentLength()
            body.byteStream().use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) {
                            val percent = (done * 100 / total).toInt()
                            if (percent != last) {
                                last = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) error("não consegui salvar o arquivo")
        target
    }

/** Opens the installer of Android for [file]. Returns a short note for the player (what to do next), or null */
private fun installApk(context: Context, file: File): String? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            //Android asks the player once to let this app install apps; after that the button "Instalar" works
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "Permita \"instalar apps desconhecidos\" para o Plag, volte aqui e toque em Instalar."
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            null
        }
    } catch (e: Exception) {
        "Não consegui abrir o instalador: ${e.message ?: "erro"}"
    }
}

/** An app that runs Minecraft Rust Edition */
private class RustApp(val pkg: String, val name: String)

/** The apps the launcher can open, in the order it tries them (the first one installed wins) */
private val RUST_APPS = listOf(
    RustApp("com.wanderstest3.pojarush", "Pojarush"),
    RustApp("io.github.juanluci.starling", "Minecraft Rust Edition"),
    RustApp("com.torchclient.game", "Torch Client")
)

/** The app of Minecraft Rust Edition that is installed on the phone and its version, or null when there is none */
private fun installedRustApp(context: Context): Pair<RustApp, String>? {
    for (app in RUST_APPS) {
        try {
            val version = context.packageManager.getPackageInfo(app.pkg, 0).versionName ?: "?"
            return app to version
        } catch (_: Exception) {
        }
    }
    return null
}

/**
 * "Jogar" of the Rust Edition: opens Minecraft Rust Edition from the launcher with one touch. When it is not installed yet,
 * the same button takes the player to the download. It is checked again every time the launcher comes back to the front
 * (after the Android installer closes).
 */
@Composable
internal fun RustPlayButton(onNeedDownload: (() -> Unit)?) {
    val context = LocalContext.current
    var found by remember { mutableStateOf(installedRustApp(context)) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) found = installedRustApp(context)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var note by remember { mutableStateOf<String?>(null) }
    val current = found
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (current != null) {
            val (app, version) = current
            Text("Minecraft Rust Edition instalado (${app.name} $version).", fontSize = 12.sp)
            RustActionButton("Jogar Minecraft Rust Edition") {
                val intent = context.packageManager.getLaunchIntentForPackage(app.pkg)
                if (intent == null) {
                    note = "Não consegui abrir o ${app.name}."
                } else {
                    try {
                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        note = "Não consegui abrir o ${app.name}: ${e.message ?: "erro"}"
                    }
                }
            }
        } else if (onNeedDownload != null) {
            Text("Minecraft Rust Edition ainda não está instalado neste celular.", fontSize = 12.sp)
            RustActionButton("Baixar e instalar para jogar", onNeedDownload)
        }
        note?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
