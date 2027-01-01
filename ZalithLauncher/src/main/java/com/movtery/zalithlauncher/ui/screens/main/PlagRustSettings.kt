/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: the settings of the game, by category (Vídeo, Desempenho, Som, Controles, Plag). The engine ones are saved in the
 * settings file (files/android-launcher.json) and read by the game when it opens; nothing here limits the FPS.
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.setting.AllSettings
import org.json.JSONObject
import java.io.File

/** Reads and writes the game's settings file (only the keys that are changed; the game fills in the rest) */
internal object PlagRustConfig {
    private fun file(context: Context) = File(context.filesDir, "android-launcher.json")

    fun read(context: Context): JSONObject =
        runCatching { JSONObject(file(context).readText()) }.getOrElse { JSONObject() }

    fun write(context: Context, edit: JSONObject.() -> Unit) {
        val json = read(context)
        json.edit()
        val part = File(context.filesDir, "android-launcher.plag")
        part.writeText(json.toString(2))
        file(context).delete()
        part.renameTo(file(context))
    }
}

private enum class RustConfigCategory(val label: String) {
    VIDEO("Vídeo"),
    PERFORMANCE("Desempenho"),
    SOUND("Som"),
    CONTROLS("Controles"),
    PLAG("Plag")
}

@Composable
internal fun ChoiceRow(title: String, summary: String, options: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(summary, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, label) -> RustChip(label, current == value) { onPick(value) } }
        }
    }
}

/** Ajustes of the Rust Edition, split by category */
@Composable
internal fun RustSettingsScreen() {
    val context = LocalContext.current
    var category by remember { mutableStateOf(RustConfigCategory.VIDEO) }
    var config by remember { mutableStateOf(PlagRustConfig.read(context)) }
    fun change(edit: JSONObject.() -> Unit) {
        PlagRustConfig.write(context, edit)
        config = PlagRustConfig.read(context)
    }
    var options by remember { mutableStateOf(PlagRustOptions.toApply(context)) }
    val setOption: (RustOptionSpec, String) -> Unit = { spec, value ->
        PlagRustOptions.save(context, spec.key, value)
        options = PlagRustOptions.toApply(context)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RustConfigCategory.entries.forEach { RustChip(it.label, category == it) { category = it } }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (category) {
                    RustConfigCategory.VIDEO -> {
                        ChoiceRow(
                            "Renderizador", "Como o jogo desenha. Se travar ou ficar com a tela estranha, volte para o compatível.",
                            listOf("vulkan-compatibility" to "Compatível", "vulkan" to "Vulkan rápido", "open-gl" to "OpenGL ES"),
                            config.optString("renderer", "vulkan-compatibility")
                        ) { v -> change { put("renderer", v) } }
                        ChoiceRow(
                            "Resolução do jogo", "Menos que 100% deixa o jogo mais leve e a imagem mais suave.",
                            listOf("100", "85", "75", "67", "50", "25").map { it to "$it%" },
                            config.optInt("render_scale", 100).toString()
                        ) { v -> change { put("render_scale", v.toInt()) } }
                        ChoiceRow(
                            "Tamanho da interface", "O tamanho dos menus do jogo.",
                            listOf("0" to "Automático", "85" to "85%", "100" to "100%", "115" to "115%", "130" to "130%"),
                            config.optInt("ui_scale_percent", 0).toString()
                        ) { v -> change { put("ui_scale_percent", v.toInt()) } }
                        ChoiceRow(
                            "Taxa de atualização da tela", "Pede ao Android mais Hz. Não limita os FPS.",
                            listOf("0" to "Padrão do sistema", "90" to "90 Hz", "120" to "120 Hz", "144" to "144 Hz", "165" to "165 Hz"),
                            config.optInt("display_hz", 0).toString()
                        ) { v -> change { put("display_hz", v.toInt()) } }
                        SwitchRow(
                            "Sem animações no jogo", "Desliga texturas animadas e movimentos de câmera para pesar menos.",
                            config.optBoolean("disable_game_animations", false)
                        ) { v -> change { put("disable_game_animations", v) } }
                        RustOptionControls(RustOptionSpecs.video, options, setOption)
                    }
                    RustConfigCategory.PERFORMANCE -> {
                        SwitchRow(
                            "Modo super desempenho", "Diminui distância de renderização e efeitos para rodar leve em celular fraco.",
                            config.optBoolean("super_perf_mode", false)
                        ) { v -> change { put("super_perf_mode", v) } }
                        SwitchRow(
                            "Envio rápido de chunks", "Carrega o mundo mais depressa ao andar.",
                            config.optBoolean("fast_chunk_upload", true)
                        ) { v -> change { put("fast_chunk_upload", v) } }
                        SwitchRow(
                            "Corte de folhas (experimental)", "Esconde folhas que não aparecem. Pode ganhar FPS em florestas.",
                            config.optBoolean("experimental_leaf_culling", false)
                        ) { v -> change { put("experimental_leaf_culling", v) } }
                        SwitchRow(
                            "Dicas de desempenho do Android", "Avisa o Android que o jogo precisa de força total.",
                            config.optBoolean("performance_hints", false)
                        ) { v -> change { put("performance_hints", v) } }
                        ChoiceRow(
                            "Threads de trabalho", "Quantos núcleos o jogo pode usar para carregar o mundo. Automático escolhe sozinho.",
                            listOf("0" to "Automático", "2" to "2", "4" to "4", "6" to "6", "8" to "8"),
                            config.optInt("worker_limit", 0).toString()
                        ) { v -> change { put("worker_limit", v.toInt()) } }
                        ChoiceRow(
                            "Cache de memória", "Memória para sons e malhas já prontas. Automático usa 80 MB.",
                            listOf("0" to "Automático", "128" to "128 MB", "256" to "256 MB", "512" to "512 MB"),
                            config.optInt("cache_budget_mib", 0).toString()
                        ) { v -> change { put("cache_budget_mib", v.toInt()) } }
                        RustOptionControls(RustOptionSpecs.performance, options, setOption)
                    }
                    RustConfigCategory.SOUND -> {
                        RustOptionControls(RustOptionSpecs.sound, options, setOption)
                    }
                    RustConfigCategory.CONTROLS -> {
                        ChoiceRow(
                            "Modo de controle", "Automático muda sozinho quando você conecta teclado, mouse ou controle.",
                            listOf("auto" to "Automático", "touch" to "Toque", "keyboard-mouse" to "Teclado e mouse", "controller" to "Controle"),
                            config.optString("input_host", "auto")
                        ) { v -> change { put("input_host", v) } }
                        RustOptionControls(RustOptionSpecs.controls, options, setOption)
                    }
                    RustConfigCategory.PLAG -> {
                        SwitchRow(
                            "Abrir direto na Rust Edition",
                            "Quando ligado, o launcher abre nesta tela em vez da Java Edition.",
                            AllSettings.plagRustStartHere.state
                        ) { AllSettings.plagRustStartHere.save(it) }
                        SwitchRow(
                            "Aba \"Arraste: Rust em Ano Novo\"",
                            "A aba na lateral direita do Início da Java Edition que abre esta tela.",
                            AllSettings.plagRustSideTab.state
                        ) { AllSettings.plagRustSideTab.save(it) }
                        Text("Tema, fontes e sons seguem os Ajustes da Java Edition.", fontSize = 12.sp)
                        RustActionButton("Voltar para a Java Edition") { PlagEdition.rust = false }
                    }
                }
            }
        }
        Text(
            "Estas escolhas entram quando você abre o jogo. Com o jogo aberto, o botão redondo do Plag abre o menu que muda as opções na hora.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
