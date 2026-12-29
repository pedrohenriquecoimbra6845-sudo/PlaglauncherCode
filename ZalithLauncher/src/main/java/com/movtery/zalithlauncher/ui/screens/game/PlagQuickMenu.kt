package com.movtery.zalithlauncher.ui.screens.game

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.movtery.zalithlauncher.setting.AllSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val styles = listOf("Clássico", "Energy", "Lateral", "Compacto", "X-Mode")
private val accents = listOf(Color(0xFFE5324B), Color(0xFF2EE66B), Color(0xFFA98BFA), Color(0xFF22D3EE), Color(0xFFFBBF24))
private val closeTimes = listOf(0, 3, 6, 10)

/** Button shown over the classic menu, to go to the new styles */
@Composable
fun PlagStyleChip(visible: Boolean) {
    if (!visible) return
    Box(Modifier.fillMaxSize().zIndex(20f).padding(10.dp), contentAlignment = Alignment.BottomEnd) {
        Chip("Estilos do menu", true, accents[0]) { AllSettings.plagMenuStyle.save(1) }
    }
}

/** The quick menu of the game in the style the player chose, with its own settings */
@Composable
fun PlagQuickMenu(visible: Boolean, fps: Int, onClose: () -> Unit, onFullMenu: () -> Unit) {
    if (!visible) return
    val style = AllSettings.plagMenuStyle.state.coerceIn(1, 4)
    val accent = accents[AllSettings.plagMenuAccent.state.coerceIn(accents.indices)]
    val right = AllSettings.plagMenuRight.state == 1
    val closeAfter = AllSettings.plagMenuAutoClose.state
    var config by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(closeAfter, touches, config) {
        if (closeAfter > 0 && !config) { delay(closeAfter * 1000L); onClose() }
    }

    val context = LocalContext.current
    var status by remember { mutableStateOf(Triple("", 0, 0)) }
    LaunchedEffect(Unit) {
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val memory = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        while (true) {
            memory.getMemoryInfo(info)
            status = Triple(
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
                (100 - info.availMem * 100 / info.totalMem).toInt()
            )
            delay(2000)
        }
    }

    val align = when (style) {
        2 -> if (right) Alignment.CenterEnd else Alignment.CenterStart
        3 -> if (right) Alignment.TopEnd else Alignment.TopStart
        4 -> Alignment.BottomCenter
        else -> Alignment.Center
    }
    val shape = when (style) {
        1 -> CutCornerShape(28.dp)
        4 -> CutCornerShape(topStart = 40.dp, topEnd = 40.dp)
        else -> RoundedCornerShape(18.dp)
    }
    Box(
        Modifier.fillMaxSize().zIndex(20f)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose),
        contentAlignment = align
    ) {
        Column(
            Modifier.padding(8.dp)
                .then(if (style == 2) Modifier.fillMaxHeight() else Modifier)
                .width(when (style) { 2 -> 260.dp; 3 -> 280.dp; 4 -> 620.dp; else -> 460.dp })
                .clip(shape).background(Color(0xE6101014)).border(2.dp, accent, shape)
                //a touch inside does not close the menu and restarts the auto close
                .clickable(remember { MutableInteractionSource() }, null) { touches++ }
                .verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (style == 4) "X-MODE" else "PLAG BOOST", color = accent, fontWeight = FontWeight.Black)
            val gauges: @Composable () -> Unit = {
                Gauge("FPS", "$fps", accent)
                Gauge("RAM", "${status.third}%", accent)
                Gauge("Bateria", "${status.second}%", accent)
                Gauge("Hora", status.first, accent)
            }
            if (style == 2) Column(horizontalAlignment = Alignment.CenterHorizontally) { gauges() }
            else Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { gauges() }

            if (config) {
                Options("Estilo", styles, style, accent) { AllSettings.plagMenuStyle.save(it) }
                Options("Cor", listOf("Vermelho", "Verde", "Roxo", "Azul", "Amarelo"), accents.indexOf(accent), accent) { AllSettings.plagMenuAccent.save(it) }
                Options("Lado (Lateral e Compacto)", listOf("Esquerda", "Direita"), if (right) 1 else 0, accent) { AllSettings.plagMenuRight.save(it) }
                Options("Fechar sozinho", listOf("Nunca", "3s", "6s", "10s"), closeTimes.indexOf(closeAfter), accent) { AllSettings.plagMenuAutoClose.save(closeTimes[it]) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(if (config) "Pronto" else "Config", config, accent) { config = !config }
                Chip("Menu completo", false, accent, onFullMenu)
                Chip("Fechar", false, accent, onClose)
            }
        }
    }
}

@Composable
private fun Gauge(label: String, value: String, accent: Color) {
    Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text(label, color = accent, fontSize = 11.sp)
    }
}

@Composable
private fun Options(title: String, names: List<String>, selected: Int, accent: Color, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, color = Color.White, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { i, name -> Chip(name, i == selected, accent) { onPick(i) } }
        }
    }
}

@Composable
private fun Chip(text: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    Text(
        text, color = Color.White, fontSize = 13.sp, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (on) accent.copy(alpha = 0.55f) else Color(0xFF2A2A31))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
