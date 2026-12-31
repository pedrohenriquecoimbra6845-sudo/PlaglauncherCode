/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.movtery.zalithlauncher.game.account.isAuthServerAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.path.DOWNLOAD_OKHTTP_CLIENT
import com.movtery.zalithlauncher.path.createRequestBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.screens.content.FirstLoginMenu
import java.io.File

/** The address of Ely.by for the login of "authentication server" accounts (authlib-injector) */
private const val ELY_BY_AUTH_SERVER = "https://authserver.ely.by/api/authlib-injector"

/**
 * Contas of the Rust Edition: the same accounts of the launcher (Microsoft, offline and Ely.by). The login screens are the
 * ones of the launcher, so the buttons take the player to them and the account chosen there is the one used here.
 */
@Composable
internal fun RustAccounts(openAccounts: (FirstLoginMenu) -> Unit) {
    val context = LocalContext.current
    val account by AccountsManager.currentAccountFlow.collectAsState()
    var note by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Conta em uso", fontWeight = FontWeight.Black, fontSize = 14.sp)
                Text(account?.username ?: "Nenhuma conta ainda", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        account == null -> "Entre com uma das contas abaixo."
                        account!!.isMicrosoftAccount() -> "Conta Microsoft"
                        account!!.isAuthServerAccount() -> "Conta de servidor de autenticação (Ely.by e parecidos)"
                        else -> "Conta offline"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Entrar", fontWeight = FontWeight.Black, fontSize = 14.sp)
                Text(
                    "Os botões abrem a tela de contas do launcher (a mesma da Java Edition) e voltam para cá depois que você escolher. A conta escolhida aqui é a que entra no Minecraft Rust Edition quando você toca em Jogar (Microsoft e Ely.by entram logadas; offline entra só com o nome), e vale também para o personagem e a capa.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RustActionButton("Microsoft") { openAccounts(FirstLoginMenu.MICROSOFT) }
                    RustActionButton("Offline") {
                        note = "Na tela que abrir, escolha \"Offline\" (conta local) e digite o nome."
                        openAccounts(FirstLoginMenu.NORMAL)
                    }
                    RustActionButton("Ely.by") {
                        copyText(context, ELY_BY_AUTH_SERVER)
                        note = "Endereço do Ely.by copiado. Na tela que abrir, escolha o servidor de autenticação, cole o endereço e entre com a conta do Ely.by."
                        openAccounts(FirstLoginMenu.NORMAL)
                    }
                }
                note?.let { Text(it, fontSize = 11.sp) }
            }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ely.by", fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text("Endereço do servidor: $ELY_BY_AUTH_SERVER", fontSize = 11.sp)
                RustActionButton("Copiar endereço") {
                    copyText(context, ELY_BY_AUTH_SERVER)
                    note = "Endereço copiado."
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Ely.by", text))
    }
}
