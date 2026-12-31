/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: the Rust engine runs INSIDE Plag. It is Horizon Android (MIT, https://github.com/Vasysik/horizon-android at tag
 * v0.7.8: a Rust rewrite of Minecraft Java 26.3), built by the "Rust Engine" workflow into libhorizon_android.so + engine-data.zip
 * and packed in the APK. "Jogar" starts its HorizonActivity (own process, ":rust"); no other app is opened.
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/** The pinned commit (tag v0.7.8) of Horizon Android that the engine is built from (same as .github/workflows/rust-engine.yml) */
internal const val RUST_ENGINE_COMMIT = "68a2c4dd1b9a9e511ad3758a79ab772b6f9e5b29"
internal const val RUST_ENGINE_SOURCE = "https://github.com/Vasysik/horizon-android/tree/v0.7.8"

/** Why the engine cannot start on this phone, or null when it can */
internal fun rustEngineProblem(context: Context): String? = when {
    Build.VERSION.SDK_INT < 28 -> "O motor Rust precisa do Android 9 ou mais novo."
    !Build.SUPPORTED_ABIS.contains("arm64-v8a") -> "O motor Rust é só para celulares de 64 bits (arm64)."
    !File(context.applicationInfo.nativeLibraryDir, "libhorizon_android.so").isFile ->
        "O motor Rust ainda não está dentro deste APK. Ele é compilado pelo GitHub (workflow \"Rust Engine\") e entra no Build seguinte."
    else -> null
}

/**
 * "Jogar" of the Rust Edition: starts the engine that is inside Plag. When the engine is not in the APK (or the phone cannot run
 * it) it says why; it never opens another app.
 */
@Composable
internal fun RustPlayButton(onNeedDownload: (() -> Unit)? = null) {
    val context = LocalContext.current
    val problem = remember { rustEngineProblem(context) }
    var note by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (problem == null) {
            Text("Motor Rust (Horizon Android) dentro do Plag.", fontSize = 12.sp)
            RustActionButton("Jogar Minecraft Rust Edition") {
                try {
                    context.startActivity(
                        Intent().setClassName(context.packageName, "dev.horizon.android.HorizonActivity")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (e: Exception) {
                    note = "Não consegui abrir o motor Rust: ${e.message ?: "erro"}"
                }
            }
        } else {
            Text(problem, fontSize = 12.sp)
            if (onNeedDownload != null) RustActionButton("Ver o estado do motor", onNeedDownload)
        }
        note?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
