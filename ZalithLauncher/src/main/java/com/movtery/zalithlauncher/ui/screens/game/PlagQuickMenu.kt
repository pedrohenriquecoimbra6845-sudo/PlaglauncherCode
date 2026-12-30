/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * The quick menu of the game: five looks that the player chooses (inspired by the game panels of gaming phones),
 * live numbers of the phone, switches that really change something, and the choice of the floating button.
 */

package com.movtery.zalithlauncher.ui.screens.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.AntiStutter
import com.movtery.zalithlauncher.tokito.PlagStats
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the player chose for the menu and for the floating button */
object PlagMenuPrefs {
    private fun store(): MMKV = MMKV.mmkvWithID("plag_menu", MMKV.MULTI_PROCESS_MODE)
    private fun read(key: String): Int = runCatching { store().decodeInt(key, 0) }.getOrDefault(0)

    var look by mutableIntStateOf(read("look"))
        private set
    var ball by mutableIntStateOf(read("ball"))
        private set

    fun saveLook(value: Int) {
        look = value
        runCatching { store().encode("look", value) }
    }

    fun saveBall(value: Int) {
        ball = value
        runCatching { store().encode("ball", value) }
    }
}

private val Looks = listOf("Arena", "Cockpit", "Arco X", "Turbo", "Barra")
private val Balls = listOf("Minecraft", "Anel Turbo", "Alça", "Hexágono")
private val Accents = listOf(Color(0xFFFF2D46), Color(0xFF22E57A), Color(0xFFA855F7), Color(0xFF22D3EE), Color(0xFFFFB020))
private val AccentNames = listOf("Vermelho", "Verde", "Roxo", "Azul", "Laranja")
private val CloseTimes = listOf(0, 3, 6, 10)
private val Ink = Color(0xFFF4F4F6)
private val Faded = Color(0xFF9B9BA6)
private val Panel = Color(0xF2121216)
private val Tile = Color(0xFF26262E)

private fun accentNow(): Color = Accents[AllSettings.plagMenuAccent.getValue().coerceIn(0, Accents.size - 1)]

private fun Context.activity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper && current !is Activity) current = current.baseContext
    return current as? Activity
}

/** The numbers on the screen */
private class Live(val time: String, val sample: PlagStats.Sample?) {
    val cpu get() = sample?.cpuPercent ?: -1
    val gpu get() = sample?.gpuPercent ?: -1
    val ram get() = sample?.ramPercent ?: -1
    val battery get() = sample?.batteryPercent ?: -1
    val temp: String
        get() = sample?.tempC?.takeIf { !it.isNaN() }?.let { "${it.roundToInt()}°" } ?: "—"
}

private fun percent(value: Int) = if (value < 0) "—" else "$value%"

private class Toggle(val label: String, val icon: Int, val on: Boolean, val action: () -> Unit)

/** Button shown over the full menu, to go back to the quick menu */
@Composable
fun PlagStyleChip(visible: Boolean) {
    if (!visible) return
    Box(Modifier.fillMaxSize().zIndex(20f).padding(10.dp), contentAlignment = Alignment.BottomEnd) {
        Chip("Menu Plag", true, accentNow()) { AllSettings.plagMenuStyle.save(1) }
    }
}

/** The quick menu of the game in the look that the player chose */
@Composable
fun PlagQuickMenu(visible: Boolean, fps: Int, onClose: () -> Unit, onFullMenu: () -> Unit) {
    if (!visible) return
    val accent = Accents[AllSettings.plagMenuAccent.state.coerceIn(0, Accents.size - 1)]
    val context = LocalContext.current
    val activity = remember(context) { context.activity() }
    var config by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    var locked by remember {
        mutableStateOf(activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED)
    }
    val closeAfter = AllSettings.plagMenuAutoClose.state
    LaunchedEffect(closeAfter, touches, config) {
        if (closeAfter > 0 && !config) {
            delay(closeAfter * 1000L)
            onClose()
        }
    }

    var live by remember { mutableStateOf(Live("", null)) }
    LaunchedEffect(Unit) {
        val sampler = withContext(Dispatchers.IO) { PlagStats.Sampler(context) }
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            val sample = withContext(Dispatchers.IO) { runCatching { sampler.read() }.getOrNull() }
            live = Live(clock.format(Date()), sample)
            delay(1000L)
        }
    }

    val panelOn = AllSettings.statsRam.state
    val free = AllSettings.perfSpeedCap.state
    val max = AllSettings.perfMaxFpsMode.state
    val recording = AntiStutter.phase == AntiStutter.Phase.RECORDING
    val toggles = listOf(
        Toggle("Painel", R.drawable.ic_dashboard_outlined, panelOn) {
            val next = !panelOn
            AllSettings.statsRam.save(next)
            AllSettings.statsBattery.save(next)
            AllSettings.statsCpu.save(next)
            AllSettings.statsGpu.save(next)
            AllSettings.statsTemp.save(next)
        },
        Toggle("Travadas", R.drawable.ic_star_filled, recording) {
            if (AntiStutter.available) {
                AntiStutter.startRecording()
                //the menu leaves, so the camera can move while it records
                onClose()
            }
        },
        Toggle("FPS livre*", R.drawable.ic_sports_esports_filled, free) { AllSettings.perfSpeedCap.save(!free) },
        Toggle("Máximo*", R.drawable.ic_java, max) { AllSettings.perfMaxFpsMode.save(!max) },
        Toggle("Travar giro", R.drawable.ic_refresh, locked) {
            locked = !locked
            activity?.requestedOrientation =
                if (locked) ActivityInfo.SCREEN_ORIENTATION_LOCKED else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        },
        Toggle("Completo", R.drawable.ic_settings_filled, false, onFullMenu),
        Toggle("Visual", R.drawable.ic_photo_library_outlined, config) { config = !config },
        Toggle("Fechar", R.drawable.ic_close, false, onClose)
    )

    Box(
        Modifier
            .fillMaxSize()
            .zIndex(20f)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
    ) {
        //a touch inside a panel does not close the menu and restarts the automatic close
        val hold = Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = { touches++ })
        if (config) {
            LookSettings(accent, hold) { config = false }
        } else {
            when (PlagMenuPrefs.look.coerceIn(0, Looks.size - 1)) {
                0 -> ArenaLook(live, fps, accent, toggles, hold)
                1 -> CockpitLook(live, fps, accent, toggles, hold)
                2 -> ArcLook(live, fps, accent, toggles, hold)
                3 -> TurboLook(live, fps, accent, toggles, hold)
                else -> BarLook(live, fps, accent, toggles, hold)
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ pieces

@Composable
private fun Chip(text: String, on: Boolean, accent: Color, onClick: () -> Unit) {
    Text(
        text,
        color = Ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (on) accent.copy(alpha = 0.6f) else Tile)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

@Composable
private fun RoundToggle(toggle: Toggle, accent: Color, size: Dp = 40.dp, shape: Shape = CircleShape) {
    Column(
        modifier = Modifier.width(size + 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(if (toggle.on) accent else Tile)
                .border(1.dp, if (toggle.on) Color.White.copy(alpha = 0.6f) else accent.copy(alpha = 0.35f), shape)
                .clickable(onClick = toggle.action),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(toggle.icon),
                contentDescription = toggle.label,
                tint = Ink,
                modifier = Modifier.size(size * 0.48f)
            )
        }
        Text(toggle.label, color = if (toggle.on) Ink else Faded, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A round gauge with ticks: [part] from 0 to 1 */
@Composable
private fun ArcGauge(title: String, value: String, unit: String, part: Float, accent: Color, size: Dp = 110.dp) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = this.size.minDimension / 2f
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val ticks = 36
                for (i in 0 until ticks) {
                    val angle = Math.toRadians(135.0 + 270.0 * i / (ticks - 1))
                    val c = cos(angle).toFloat()
                    val s = sin(angle).toFloat()
                    val lit = i <= (part.coerceIn(0f, 1f) * (ticks - 1)) && part > 0f
                    drawLine(
                        if (lit) accent else Color(0xFF3A3A44),
                        Offset(center.x + c * radius * 0.78f, center.y + s * radius * 0.78f),
                        Offset(center.x + c * radius * 0.96f, center.y + s * radius * 0.96f),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                drawCircle(accent.copy(alpha = 0.18f), radius * 0.64f, center, style = Stroke(1.5.dp.toPx()))
                drawCircle(
                    Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), center, radius * 0.66f),
                    radius * 0.66f,
                    center
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
                Text(unit, color = Faded, fontSize = 10.sp)
            }
        }
    }
}

/** A dial with a needle */
@Composable
private fun Dial(label: String, part: Int, accent: Color, size: Dp = 96.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent), center, radius), radius, center)
            drawCircle(Color(0xFF1C0C0F), radius * 0.78f, center)
            val sweep = 270f * (part.coerceIn(0, 100) / 100f)
            val box = Size(radius * 1.56f, radius * 1.56f)
            val corner = Offset(center.x - radius * 0.78f, center.y - radius * 0.78f)
            drawArc(Color(0xFF45161D), 135f, 270f, false, corner, box, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
            drawArc(accent, 135f, sweep, false, corner, box, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round))
            val angle = Math.toRadians(135.0 + sweep)
            drawLine(
                Ink,
                center,
                Offset(center.x + cos(angle).toFloat() * radius * 0.62f, center.y + sin(angle).toFloat() * radius * 0.62f),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(Ink, 3.dp.toPx(), center)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = size * 0.4f)) {
            Text(percent(part), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
            Text(label, color = Faded, fontSize = 9.sp)
        }
    }
}

/** A bent bar of slanted pieces at the side of the screen, lit from the bottom */
private fun DrawScope.wing(part: Float, accent: Color, mirrored: Boolean) {
    val w = size.width
    val h = size.height
    val count = 18
    val thick = w * 0.34f
    for (i in 0 until count) {
        val from = i / count.toFloat()
        val to = (i + 0.78f) / count
        fun edge(t: Float): Float {
            //a point in the middle of the height: the bar bends towards the game
            val bend = 1f - kotlin.math.abs(t - 0.5f) * 2f
            val x = (w - thick) * bend.coerceIn(0f, 0.85f) / 0.85f
            return if (mirrored) w - thick - x else x
        }
        val y1 = h * from
        val y2 = h * to
        val piece = Path().apply {
            moveTo(edge(from), y1)
            lineTo(edge(from) + thick, y1)
            lineTo(edge(to) + thick, y2)
            lineTo(edge(to), y2)
            close()
        }
        val lit = 1f - from <= part.coerceIn(0f, 1f) + 0.02f
        drawPath(piece, if (lit) accent.copy(alpha = 0.55f + 0.45f * from) else Color(0x66505058))
    }
}

@Composable
private fun LevelSliders(accent: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val window = remember(context) { context.activity()?.window }
    val top = remember { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1 }
    var volume by remember { mutableFloatStateOf((audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0) / top.toFloat()) }
    var light by remember {
        mutableFloatStateOf(window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.6f)
    }
    val colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color(0xFF44444E))
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Som", color = Faded, fontSize = 10.sp)
        Slider(
            value = volume,
            onValueChange = {
                volume = it
                runCatching { audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (it * top).roundToInt(), 0) }
            },
            colors = colors,
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text("Brilho", color = Faded, fontSize = 10.sp)
        Slider(
            value = light,
            onValueChange = { next ->
                light = next
                window?.let { it.attributes = it.attributes.apply { screenBrightness = next.coerceIn(0.05f, 1f) } }
            },
            colors = colors,
            modifier = Modifier.weight(1f).height(26.dp)
        )
    }
}

@Composable
private fun Note() {
    Text("* vale a partir do próximo jogo", color = Faded, fontSize = 9.sp)
}

// ------------------------------------------------------------------------------------------------ looks

/** Arena: a panel with a side rail, the header, shortcuts and two big gauges */
@Composable
private fun BoxScope.ArenaLook(live: Live, fps: Int, accent: Color, toggles: List<Toggle>, hold: Modifier) {
    var page by remember { mutableIntStateOf(0) }
    val shape = CutCornerShape(topStart = 22.dp, bottomEnd = 22.dp, topEnd = 8.dp, bottomStart = 8.dp)
    Row(
        Modifier
            .align(Alignment.Center)
            .width(540.dp)
            .height(300.dp)
            .clip(shape)
            .background(Panel)
            .border(1.5.dp, accent.copy(alpha = 0.8f), shape)
            .then(hold)
    ) {
        Column(
            Modifier.width(84.dp).height(300.dp).background(Color(0xFF0C0C10)).padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            listOf("Início", "Turbo", "Tela").forEachIndexed { index, name ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { page = index }
                ) {
                    Box(Modifier.size(width = 34.dp, height = 4.dp).background(if (page == index) accent else Color.Transparent))
                    Spacer(Modifier.height(6.dp))
                    Text(name, color = if (page == index) Ink else Faded, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Plag Launcher", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("${live.time}  •  ${percent(live.battery)}  •  ${live.temp}", color = Faded, fontSize = 11.sp)
                }
                Text("GAME SPACE", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                toggles.takeLast(3).forEach { RoundToggle(it, accent, 34.dp, CutCornerShape(9.dp)) }
                toggles.take(2).forEach { RoundToggle(it, accent, 34.dp, CutCornerShape(9.dp)) }
            }
            when (page) {
                0 -> {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                        ArcGauge("Taxa de quadros", "$fps", "fps", fps / 240f, accent)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Bateria", color = Faded, fontSize = 11.sp)
                            Text(percent(live.battery), color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Text(live.time, color = Faded, fontSize = 12.sp)
                        }
                        ArcGauge("Memória", percent(live.ram), "RAM", live.ram / 100f, accent)
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                        Text("CPU ${percent(live.cpu)}", color = Faded, fontSize = 11.sp)
                        Text("GPU ${percent(live.gpu)}", color = Faded, fontSize = 11.sp)
                        Text("TEMP ${live.temp}", color = Faded, fontSize = 11.sp)
                    }
                }
                1 -> {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                        toggles.subList(1, 5).forEach { RoundToggle(it, accent, 46.dp, CutCornerShape(12.dp)) }
                    }
                    Note()
                }
                else -> LevelSliders(accent, Modifier.fillMaxWidth().padding(top = 18.dp))
            }
        }
    }
}

/** Cockpit: two wings at the sides, the middle of the screen stays free to see the game */
@Composable
private fun BoxScope.CockpitLook(live: Live, fps: Int, accent: Color, toggles: List<Toggle>, hold: Modifier) {
    @Composable
    fun Side(left: Boolean, name: String, value: Int, list: List<Toggle>, modifier: Modifier) {
        val tiles: @Composable () -> Unit = {
            Column(
                Modifier.width(78.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                list.forEach { RoundToggle(it, accent, 44.dp, RoundedCornerShape(10.dp)) }
            }
        }
        val meter: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(percent(value), color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
                Dial(name, value, accent, 100.dp)
                Text(name, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            }
        }
        Row(
            modifier.then(hold).background(
                Brush.horizontalGradient(
                    if (left) listOf(Color(0xF00A0A10), Color(0xC00A0A10), Color.Transparent)
                    else listOf(Color.Transparent, Color(0xC00A0A10), Color(0xF00A0A10))
                )
            ).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bar: @Composable () -> Unit = {
                Canvas(Modifier.width(62.dp).fillMaxSize()) { wing(value.coerceAtLeast(0) / 100f, accent, !left) }
            }
            if (left) {
                tiles()
                meter()
                bar()
            } else {
                bar()
                meter()
                tiles()
            }
        }
    }
    Side(true, "CPU", live.cpu, toggles.take(4), Modifier.align(Alignment.CenterStart).width(270.dp).fillMaxSize())
    Side(false, "GPU", live.gpu, toggles.drop(4), Modifier.align(Alignment.CenterEnd).width(270.dp).fillMaxSize())
    Text(
        "PLAG  •  $fps FPS  •  ${live.time}  •  ${percent(live.battery)}  •  ${live.temp}",
        color = Ink,
        fontSize = 12.sp,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 10.dp)
            .clip(CircleShape)
            .background(Panel)
            .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 16.dp, vertical = 7.dp)
    )
}

/** Arco X: an angular panel at the bottom with the mode tab, switches at both sides and the logo in the middle */
@Composable
private fun BoxScope.ArcLook(live: Live, fps: Int, accent: Color, toggles: List<Toggle>, hold: Modifier) {
    Column(
        Modifier.align(Alignment.BottomCenter).width(620.dp).then(hold),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "X-MODE",
            color = Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 3.sp,
            modifier = Modifier
                .clip(CutCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.45f))))
                .padding(horizontal = 60.dp, vertical = 7.dp)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CutCornerShape(topStart = 56.dp, topEnd = 56.dp))
                .background(Panel)
                .drawBehind {
                    val stroke = 1.5.dp.toPx()
                    val cut = 56.dp.toPx()
                    drawLine(accent, Offset(0f, cut), Offset(cut, 0f), stroke)
                    drawLine(accent, Offset(cut, 0f), Offset(size.width - cut, 0f), stroke)
                    drawLine(accent, Offset(size.width - cut, 0f), Offset(size.width, cut), stroke)
                    //the slanted pieces of the sides: processor at the left, graphics at the right
                    for (i in 0 until 6) {
                        val y = size.height - (i + 1) * size.height / 8f
                        val left = 1f - i / 6f <= live.cpu / 100f + 0.17f
                        val right = 1f - i / 6f <= live.gpu / 100f + 0.17f
                        drawLine(accent.copy(alpha = if (left) 1f else 0.25f), Offset(6.dp.toPx() + i * 4.dp.toPx(), y), Offset(30.dp.toPx() + i * 4.dp.toPx(), y - 10.dp.toPx()), 7.dp.toPx())
                        drawLine(accent.copy(alpha = if (right) 1f else 0.25f), Offset(size.width - 6.dp.toPx() - i * 4.dp.toPx(), y), Offset(size.width - 30.dp.toPx() - i * 4.dp.toPx(), y - 10.dp.toPx()), 7.dp.toPx())
                    }
                }
                .padding(horizontal = 46.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            @Composable
            fun Grid(list: List<Toggle>) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { RoundToggle(it, accent, 42.dp) } }
                    }
                }
            }
            Grid(toggles.take(4))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${live.time}   ${percent(live.battery)}", color = Faded, fontSize = 12.sp)
                Text("PLAG", color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, letterSpacing = 4.sp)
                Box(Modifier.size(width = 130.dp, height = 3.dp).background(accent))
                Spacer(Modifier.height(8.dp))
                Text("$fps FPS  •  ${live.temp}", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
                Text("CPU ${percent(live.cpu)}   GPU ${percent(live.gpu)}", color = Faded, fontSize = 11.sp)
                Note()
            }
            Grid(toggles.drop(4))
        }
    }
}

/** Turbo: a tall card at the side with two dials and the mode selector */
@Composable
private fun BoxScope.TurboLook(live: Live, fps: Int, accent: Color, toggles: List<Toggle>, hold: Modifier) {
    val right = AllSettings.plagMenuRight.state == 1
    val free = AllSettings.perfSpeedCap.state
    val max = AllSettings.perfMaxFpsMode.state
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .align(if (right) Alignment.CenterEnd else Alignment.CenterStart)
            .padding(8.dp)
            .width(320.dp)
            .clip(shape)
            .background(Panel)
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .then(hold)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("PLAG BOOST", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, modifier = Modifier.weight(1f))
            Text("${percent(live.battery)}  ${live.time}", color = Faded, fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            toggles.takeLast(3).forEach { RoundToggle(it, accent, 38.dp) }
            RoundToggle(toggles[0], accent, 38.dp)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Dial("CPU", live.cpu, accent, 104.dp)
            Dial("GPU", live.gpu, accent, 104.dp)
        }
        Text("FPS $fps   •   RAM ${percent(live.ram)}   •   ${live.temp}", color = Ink, fontSize = 12.sp, textAlign = TextAlign.Center)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Tile).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf("Padrão", "Livre*", "Máximo*").forEachIndexed { index, name ->
                val on = when (index) {
                    0 -> !free && !max
                    1 -> free && !max
                    else -> max
                }
                Text(
                    name,
                    color = if (on) accent else Faded,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (on) Color(0xFF12121A) else Color.Transparent)
                        .border(1.dp, if (on) accent else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable {
                            AllSettings.perfSpeedCap.save(index == 1)
                            AllSettings.perfMaxFpsMode.save(index == 2)
                        }
                        .padding(vertical = 7.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            RoundToggle(toggles[1], accent, 42.dp)
            RoundToggle(toggles[4], accent, 42.dp)
        }
        Note()
    }
}

/** Barra: a wide bar at the top with the numbers in the middle and the sound and light below it */
@Composable
private fun BoxScope.BarLook(live: Live, fps: Int, accent: Color, toggles: List<Toggle>, hold: Modifier) {
    Column(
        Modifier.align(Alignment.TopCenter).padding(top = 6.dp).width(660.dp).then(hold),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val shape = CutCornerShape(18.dp)
        Text("${live.time}    Bateria ${percent(live.battery)}    ${live.temp}", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xF4090B0E))
                .border(1.dp, accent.copy(alpha = 0.75f), shape)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            @Composable
            fun Grid(list: List<Toggle>) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEach { RoundToggle(it, accent, 44.dp) } }
                    }
                }
            }
            Grid(toggles.take(4))
            Row(
                Modifier.drawBehind {
                    val thick = 8.dp.toPx()
                    val box = Size(size.height, size.height)
                    for (i in 0 until 7) {
                        val lit = i < (live.ram.coerceAtLeast(0) * 7) / 100
                        val color = if (lit) accent else Color(0xFF33343C)
                        drawArc(color, 140f + i * 12f, 9f, false, Offset(0f, 0f), box, style = Stroke(thick))
                        drawArc(color, 40f - i * 12f - 9f, 9f, false, Offset(size.width - size.height, 0f), box, style = Stroke(thick))
                    }
                }.padding(horizontal = 26.dp, vertical = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                listOf("RAM" to percent(live.ram), "FPS" to "$fps", "CPU" to percent(live.cpu)).forEach { (name, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value, color = if (name == "FPS") accent else Ink, fontSize = 22.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
                        Text(name, color = Faded, fontSize = 10.sp)
                    }
                }
            }
            Grid(toggles.drop(4))
        }
        LevelSliders(accent, Modifier.fillMaxWidth().clip(CircleShape).background(Color(0xE6090B0E)).padding(horizontal = 18.dp, vertical = 4.dp))
    }
}

// ------------------------------------------------------------------------------------------------ choices

@Composable
private fun Choice(title: String, names: List<String>, selected: Int, accent: Color, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Faded, fontSize = 11.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { index, name -> Chip(name, index == selected, accent) { onPick(index) } }
        }
    }
}

@Composable
private fun BoxScope.LookSettings(accent: Color, hold: Modifier, onDone: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .align(Alignment.Center)
            .width(440.dp)
            .padding(8.dp)
            .clip(shape)
            .background(Panel)
            .border(1.5.dp, accent, shape)
            .then(hold)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Visual do menu", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black)
        Choice("Menu", Looks, PlagMenuPrefs.look, accent) { PlagMenuPrefs.saveLook(it) }
        Choice("Bolinha", Balls, PlagMenuPrefs.ball, accent) { PlagMenuPrefs.saveBall(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Prévia:", color = Faded, fontSize = 11.sp)
            if (PlagMenuPrefs.ball == 0) {
                Text("o bloco com a estrela do FPS", color = Ink, fontSize = 11.sp)
            } else {
                PlagBallFace(PlagMenuPrefs.ball, false, 44.dp, 120)
            }
        }
        Choice("Cor", AccentNames, AllSettings.plagMenuAccent.state, accent) { AllSettings.plagMenuAccent.save(it) }
        Choice("Lado do menu Turbo", listOf("Esquerda", "Direita"), AllSettings.plagMenuRight.state, accent) {
            AllSettings.plagMenuRight.save(it)
        }
        Choice("Fechar sozinho", listOf("Nunca", "3s", "6s", "10s"), CloseTimes.indexOf(AllSettings.plagMenuAutoClose.state), accent) {
            AllSettings.plagMenuAutoClose.save(CloseTimes[it])
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Pronto", true, accent, onDone)
            Chip("Usar o menu clássico", false, accent) { AllSettings.plagMenuStyle.save(0) }
        }
    }
}

// ------------------------------------------------------------------------------------------------ the floating button

/** The other looks of the floating button (the first one, the Minecraft block, is drawn by GameBall) */
@Composable
fun PlagBallFace(style: Int, opened: Boolean, size: Dp, fps: Int) {
    val accent = Accents[AllSettings.plagMenuAccent.state.coerceIn(0, Accents.size - 1)]
    when (style) {
        //a ring that fills with the FPS
        1 -> Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = this.size.minDimension * 0.1f
                val corner = Offset(stroke, stroke)
                val box = Size(this.size.width - stroke * 2f, this.size.height - stroke * 2f)
                drawCircle(Color(0xE6120E12))
                drawArc(Color(0x55FFFFFF), 135f, 270f, false, corner, box, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(accent, 135f, 270f * (fps / 240f).coerceIn(0f, 1f), false, corner, box, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text(if (opened) "×" else if (fps > 0) "$fps" else "—", color = Ink, fontSize = (size.value * 0.3f).sp, fontWeight = FontWeight.Black)
        }
        //the thin handle of a game panel
        2 -> Box(
            Modifier
                .size(width = size * 0.3f, height = size * 1.45f)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF4A0D16), Color.White, accent, Color(0xFF4A0D16))))
                .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape)
        )
        //a neon hexagon
        else -> Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = this.size.minDimension / 2f
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val hexagon = Path().apply {
                    for (i in 0 until 6) {
                        val angle = Math.toRadians(60.0 * i - 90.0)
                        val x = center.x + cos(angle).toFloat() * radius * 0.92f
                        val y = center.y + sin(angle).toFloat() * radius * 0.92f
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(hexagon, Color(0xE6101016))
                drawPath(hexagon, accent.copy(alpha = 0.35f), style = Stroke(radius * 0.22f))
                drawPath(hexagon, if (opened) Color.White else accent, style = Stroke(radius * 0.08f))
            }
            Text("P", color = Ink, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        }
    }
}
