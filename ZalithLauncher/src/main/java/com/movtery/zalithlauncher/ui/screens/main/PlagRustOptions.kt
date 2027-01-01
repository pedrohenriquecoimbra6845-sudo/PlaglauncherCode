/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: the options of the game itself (view distance, FOV, sound, controls...). They are changed in Plag's settings
 * (saved in files/plag-options.json and sent to the game as soon as it opens) and in Plag's menu inside the game (sent live
 * through the game's local control channel, which also saves them in the game's options.txt).
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.File
import java.util.Locale

internal enum class RustOptionKind { SWITCH, INT, DECIMAL, CHOICE }

internal data class RustOptionSpec(
    val key: String,
    val label: String,
    val hint: String,
    val kind: RustOptionKind,
    val default: String,
    val min: Double = 0.0,
    val max: Double = 1.0,
    val step: Double = 1.0,
    val choices: List<Pair<String, String>> = emptyList()
)

/** The options of the game that Plag offers (names and ranges are the game's own options.txt ones) */
internal object RustOptionSpecs {
    private fun sound(source: String, label: String) = RustOptionSpec(
        "soundCategory_$source", label, "", RustOptionKind.DECIMAL, "1.0", 0.0, 1.0, 0.05
    )

    val video = listOf(
        RustOptionSpec("renderDistance", "Distância de renderização", "Quantos chunks aparecem ao redor. Menos pesa menos.", RustOptionKind.INT, "12", 2.0, 32.0),
        RustOptionSpec("simulationDistance", "Distância de simulação", "Até onde mobs e plantações funcionam.", RustOptionKind.INT, "12", 5.0, 32.0),
        RustOptionSpec("fov", "Campo de visão", "", RustOptionKind.INT, "70", 30.0, 110.0),
        RustOptionSpec(
            "guiScale", "Tamanho dos menus do jogo", "Automático escolhe sozinho.", RustOptionKind.CHOICE, "0",
            choices = listOf("0" to "Automático", "1" to "1", "2" to "2", "3" to "3", "4" to "4")
        ),
        RustOptionSpec(
            "renderClouds", "Nuvens", "", RustOptionKind.CHOICE, "true",
            choices = listOf("false" to "Desligadas", "fast" to "Rápidas", "true" to "Bonitas")
        ),
        RustOptionSpec(
            "particles", "Partículas", "", RustOptionKind.CHOICE, "0",
            choices = listOf("0" to "Todas", "1" to "Menos", "2" to "Mínimas")
        ),
        RustOptionSpec("ao", "Iluminação suave", "Sombras suaves nos cantos dos blocos.", RustOptionKind.SWITCH, "true"),
        RustOptionSpec("cutoutLeaves", "Folhas recortadas", "Desligado deixa as folhas sólidas e mais leves.", RustOptionKind.SWITCH, "true"),
        RustOptionSpec("entityShadows", "Sombras de seres", "", RustOptionKind.SWITCH, "true"),
        RustOptionSpec("entityDistanceScaling", "Distância dos seres", "Até onde mobs e jogadores aparecem.", RustOptionKind.DECIMAL, "1.0", 0.5, 5.0, 0.25),
        RustOptionSpec("biomeBlendRadius", "Mistura de biomas", "", RustOptionKind.INT, "2", 0.0, 7.0),
        RustOptionSpec("mipmapLevels", "Níveis de mipmap", "", RustOptionKind.INT, "4", 0.0, 4.0)
    )

    val performance = listOf(
        RustOptionSpec(
            "enableVsync", "VSync", "Ligado trava os FPS no Hz da tela. O Plag abre com ele desligado, sem limite de FPS.",
            RustOptionKind.SWITCH, "false"
        )
    )

    val sound = listOf(
        sound("master", "Volume geral"),
        sound("music", "Música"),
        sound("block", "Blocos"),
        sound("hostile", "Criaturas hostis"),
        sound("neutral", "Criaturas neutras"),
        sound("player", "Jogadores"),
        sound("ambient", "Ambiente"),
        sound("weather", "Clima")
    )

    val controls = listOf(
        RustOptionSpec("mouseSensitivity", "Sensibilidade da câmera", "", RustOptionKind.DECIMAL, "0.5", 0.0, 1.0, 0.05),
        RustOptionSpec("autoJump", "Pulo automático", "", RustOptionKind.SWITCH, "false"),
        RustOptionSpec("bobView", "Balanço da câmera ao andar", "", RustOptionKind.SWITCH, "true")
    )

    val all = video + performance + sound + controls
}

/** What Plag wants the game's options to be; applied right after the game opens */
internal object PlagRustOptions {
    /** Plag opens the game without a FPS limit: vsync off and the game's own limit at its top value (260 = unlimited) */
    private val launchDefaults = mapOf("enableVsync" to "false", "maxFps" to "260")

    private fun file(context: Context) = File(context.filesDir, "plag-options.json")

    @Synchronized
    fun saved(context: Context): Map<String, String> {
        val json = runCatching { JSONObject(file(context).readText()) }.getOrElse { JSONObject() }
        return json.keys().asSequence().associateWith { json.optString(it) }
    }

    @Synchronized
    fun save(context: Context, key: String, value: String) {
        val json = runCatching { JSONObject(file(context).readText()) }.getOrElse { JSONObject() }
        json.put(key, value)
        val part = File(context.filesDir, "plag-options.partial")
        part.writeText(json.toString())
        file(context).delete()
        part.renameTo(file(context))
    }

    fun toApply(context: Context): Map<String, String> = launchDefaults + saved(context)
}

/** The option controls, the same in Plag's settings and in the menu inside the game */
@Composable
internal fun RustOptionControls(
    specs: List<RustOptionSpec>,
    values: Map<String, String>,
    onSet: (RustOptionSpec, String) -> Unit
) {
    specs.forEach { spec ->
        val current = values[spec.key] ?: spec.default
        when (spec.kind) {
            RustOptionKind.SWITCH -> SwitchRow(spec.label, spec.hint, current == "true") { onSet(spec, it.toString()) }
            RustOptionKind.CHOICE -> ChoiceRow(spec.label, spec.hint, spec.choices, current) { onSet(spec, it) }
            RustOptionKind.INT, RustOptionKind.DECIMAL -> RustSliderRow(spec, current, onSet)
        }
    }
}

@Composable
private fun RustSliderRow(spec: RustOptionSpec, current: String, onSet: (RustOptionSpec, String) -> Unit) {
    val integer = spec.kind == RustOptionKind.INT
    var value by remember(spec.key, current) {
        mutableFloatStateOf((current.toDoubleOrNull() ?: spec.default.toDouble()).toFloat())
    }
    val steps = (((spec.max - spec.min) / spec.step).toInt() - 1).coerceAtLeast(0)
    fun text(v: Float): String =
        if (integer) Math.round(v).toString() else String.format(Locale.US, "%.2f", v)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(spec.label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(text(value), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        }
        if (spec.hint.isNotEmpty()) {
            Text(spec.hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onSet(spec, text(value)) },
            valueRange = spec.min.toFloat()..spec.max.toFloat(),
            steps = steps
        )
    }
}
