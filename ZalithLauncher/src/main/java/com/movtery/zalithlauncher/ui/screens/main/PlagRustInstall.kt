/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: the Rust engine runs INSIDE Plag. It is Horizon Android (MIT, https://github.com/Vasysik/horizon-android at tag
 * v0.7.8: a Rust rewrite of Minecraft Java 26.3), built by the "Rust Engine" workflow (with rust-engine/patch_engine.py, so it starts
 * straight into the game) into libhorizon_android.so + engine-data.zip and packed in the APK. Plag downloads the game files and opens
 * the game (own process, ":rust") with the Plag account; no other app is opened and the engine's own launcher is never shown.
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.account.AccountsManager
import kotlinx.coroutines.delay
import java.io.File

/** Why the engine cannot start on this phone, or null when it can */
internal fun rustEngineProblem(context: Context): String? = when {
    Build.VERSION.SDK_INT < 28 -> "O Minecraft Rust Edition precisa do Android 9 ou mais novo."
    !Build.SUPPORTED_ABIS.contains("arm64-v8a") -> "O Minecraft Rust Edition é só para celulares de 64 bits (arm64)."
    !File(context.applicationInfo.nativeLibraryDir, "libhorizon_android.so").isFile ->
        "O Minecraft Rust Edition ainda não está dentro deste APK. O GitHub o prepara na aba Actions e ele entra no Build seguinte."
    else -> null
}

/**
 * "Jogar" of the Rust Edition: downloads the game files the first time (with progress, from Mojang), then opens the game that is
 * inside Plag with the Plag account. When the engine is not in the APK (or the phone cannot run it) it says why.
 */
@Composable
internal fun RustPlayButton(onNeedDownload: (() -> Unit)? = null) {
    val context = LocalContext.current
    val problem = remember { rustEngineProblem(context) }
    val ready by PlagRustGame.ready.collectAsState()
    val install by PlagRustGame.install.collectAsState()
    val account by AccountsManager.currentAccountFlow.collectAsState()
    var note by remember { mutableStateOf<String?>(null) }
    val gameError by produceState<String?>(null) {
        while (true) {
            value = PlagRustGame.lastGameError(context)
            delay(2000)
        }
    }
    LaunchedEffect(Unit) { if (problem == null) PlagRustGame.refresh(context) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            problem != null -> {
                Text(problem, fontSize = 12.sp)
                if (onNeedDownload != null) RustActionButton("Ver o que falta", onNeedDownload)
            }
            ready -> {
                Text("Minecraft Rust Edition dentro do Plag, com a conta escolhida no Plag.", fontSize = 12.sp)
                RustActionButton("Jogar Minecraft Rust Edition") {
                    note = null
                    PlagRustGame.play(context, account) { note = it }
                }
            }
            install.running -> {
                val label = rustInstallStageLabel(install.stage)
                val mb = { bytes: Long -> bytes / (1024L * 1024L) }
                val detail = if (install.stage == 1 && install.total > 0L) " (${mb(install.done)} de ${mb(install.total)} MB)" else ""
                Text("$label$detail", fontSize = 12.sp)
                if (install.stage == 1 && install.total > 0L) {
                    LinearProgressIndicator(
                        progress = { (install.done.toFloat() / install.total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Text("Pode demorar alguns minutos. Deixe o Plag aberto.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                Text("Falta baixar os arquivos do Minecraft Rust (direto da Mojang, só na primeira vez).", fontSize = 12.sp)
                RustActionButton("Baixar Minecraft Rust Edition") {
                    note = null
                    PlagRustGame.startInstall(context)
                }
            }
        }
        install.error?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
        note?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
        gameError?.let { Text("O jogo parou: $it", fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
    }
}
