/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * The menu of the game: a glowing dock at the bottom centre (two wings of switches around the FPS, with the coolers)
 * and a settings page at the side. The colors are the ones of the layout of the launcher, in gradient.
 */

package com.movtery.zalithlauncher.ui.screens.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.Window
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import kotlin.math.roundToInt

/** What the player chose for the floating button, and what the menu switched in this session */
object PlagMenuPrefs {
    private fun store(): MMKV = MMKV.mmkvWithID("plag_menu", MMKV.MULTI_PROCESS_MODE)

    var ball by mutableIntStateOf(runCatching { store().decodeInt("ball", 0) }.getOrDefault(0))
        private set
    var cooling by mutableStateOf(false)
    var lockHz by mutableStateOf(false)

    fun saveBall(value: Int) {
        ball = value
        runCatching { store().encode("ball", value) }
    }
}

private val Balls = listOf("Minecraft", "Anel Turbo", "Alça", "Hexágono")
private val CloseTimes = listOf(0, 3, 6, 10)
private val Ink = Color(0xFFF2F3FF)
private val Faded = Color(0xFF9FA3C4)
private val Night = Color(0xFF0C0E1A)

/** The two colors of the layout of the launcher, and the backs made from them */
private class Tone(val a: Color, val b: Color) {
    val back = Brush.verticalGradient(listOf(lerp(Night, a, 0.20f).copy(alpha = 0.97f), lerp(Night, b, 0.07f).copy(alpha = 0.97f)))
    val tile = Brush.verticalGradient(listOf(lerp(Night, b, 0.24f), lerp(Night, a, 0.10f)))
    val lit = Brush.linearGradient(listOf(a, b))
}

@Composable
private fun tone(): Tone = Tone(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)

private fun Context.activity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper && current !is Activity) current = current.baseContext
    return current as? Activity
}

private class Live(val time: String, val sample: PlagStats.Sample?) {
    val cpu get() = sample?.cpuPercent ?: -1
    val battery get() = sample?.batteryPercent ?: -1
    val temp: String
        get() = sample?.tempC?.takeIf { !it.isNaN() }?.let { "${it.roundToInt()}°" } ?: "—"
}

private fun percent(value: Int) = if (value < 0) "—" else "$value%"

private class Switch(val label: String, val icon: Int, val on: Boolean, val action: () -> Unit)

/** The switches of the screen: the refresh rate and the brightness that the coolers and the lock ask for */
private fun applyScreen(window: Window?, fastest: Float) {
    window ?: return
    runCatching {
        window.attributes = window.attributes.apply {
            preferredRefreshRate = when {
                PlagMenuPrefs.cooling -> 60f
                PlagMenuPrefs.lockHz -> fastest
                else -> 0f
            }
            if (PlagMenuPrefs.cooling) screenBrightness = 0.35f
        }
    }
}

private fun brightness(window: Window?, value: Float) {
    runCatching { window?.let { it.attributes = it.attributes.apply { screenBrightness = value } } }
}

/**
 * The old full menu is not the main menu any more: it stays only as the page with all the settings of the launcher.
 * When the setting still says "classic", it is changed here, so the new menu is the one that opens.
 */
@Composable
fun PlagStyleChip(visible: Boolean) {
    val classic = AllSettings.plagMenuStyle.state == 0
    LaunchedEffect(visible, classic) {
        if (visible && classic) AllSettings.plagMenuStyle.save(1)
    }
}

/** The menu of the game: the dock, and the settings page */
@Composable
fun PlagQuickMenu(visible: Boolean, fps: Int, onClose: () -> Unit, onFullMenu: () -> Unit) {
    if (!visible) return
    val tone = tone()
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.activity() }
    val window = activity?.window
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val fastest = remember(view) { view.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f }

    var settings by remember { mutableStateOf(false) }
    var touches by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED) }
    var muted by remember { mutableStateOf(audio?.isStreamMute(AudioManager.STREAM_MUSIC) == true) }

    val closeAfter = AllSettings.plagMenuAutoClose.state
    LaunchedEffect(closeAfter, touches, settings) {
        if (closeAfter > 0 && !settings) {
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

    val free = AllSettings.perfSpeedCap.state
    val max = AllSettings.perfMaxFpsMode.state
    val ram = AllSettings.statsRam.state
    val battery = AllSettings.statsBattery.state
    val cpu = AllSettings.statsCpu.state
    val gpu = AllSettings.statsGpu.state
    val temp = AllSettings.statsTemp.state
    val recording = AntiStutter.phase == AntiStutter.Phase.RECORDING

    val toggleMeter = {
        val next = !ram
        AllSettings.statsRam.save(next)
        AllSettings.statsBattery.save(next)
        AllSettings.statsCpu.save(next)
        AllSettings.statsGpu.save(next)
        AllSettings.statsTemp.save(next)
    }
    val record = {
        if (AntiStutter.available) {
            AntiStutter.startRecording()
            onClose()
        }
    }
    val lockHz = {
        PlagMenuPrefs.lockHz = !PlagMenuPrefs.lockHz
        applyScreen(window, fastest)
    }
    val turn = {
        locked = !locked
        activity?.requestedOrientation =
            if (locked) ActivityInfo.SCREEN_ORIENTATION_LOCKED else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    val cool = {
        PlagMenuPrefs.cooling = !PlagMenuPrefs.cooling
        //leaving the coolers gives the brightness of the phone back
        if (!PlagMenuPrefs.cooling) brightness(window, -1f)
        applyScreen(window, fastest)
    }
    val mute = {
        muted = !muted
        runCatching {
            audio?.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                0
            )
        }
        Unit
    }
    fun volume(direction: Int) {
        runCatching { audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0) }
        touches++
    }

    //three in a line; the first two lines are seen, the others come up when the finger drags the side
    val left = listOf(
        Switch("FPS LIVRE*", R.drawable.ic_sports_esports_filled, free) { AllSettings.perfSpeedCap.save(!free) },
        Switch("MEDIDOR", R.drawable.ic_dashboard_outlined, ram, toggleMeter),
        Switch("TRAVAR HZ", R.drawable.ic_refresh, PlagMenuPrefs.lockHz, lockHz),
        Switch("MÁXIMO*", R.drawable.ic_java, max) { AllSettings.perfMaxFpsMode.save(!max) },
        Switch("TRAVADAS", R.drawable.ic_star_filled, recording, record),
        Switch("GIRO", R.drawable.ic_arrow_back, locked, turn),
        Switch("RAM", R.drawable.ic_dashboard_outlined, ram) { AllSettings.statsRam.save(!ram) },
        Switch("BATERIA", R.drawable.ic_plag_sun, battery) { AllSettings.statsBattery.save(!battery) },
        Switch("CPU", R.drawable.ic_java, cpu) { AllSettings.statsCpu.save(!cpu) },
        Switch("GPU", R.drawable.ic_sports_esports_filled, gpu) { AllSettings.statsGpu.save(!gpu) },
        Switch("TEMP", R.drawable.ic_star_filled, temp) { AllSettings.statsTemp.save(!temp) },
        Switch("COOLERS", R.drawable.ic_refresh, PlagMenuPrefs.cooling, cool)
    )
    val right = listOf(
        Switch("AJUSTES", R.drawable.ic_settings_filled, false) { settings = true },
        Switch("LAUNCHER", R.drawable.ic_setting_launcher, false, onFullMenu),
        Switch("MUDO", R.drawable.ic_plag_moon, muted, mute),
        Switch("BOLINHA", R.drawable.ic_photo_library_outlined, PlagMenuPrefs.ball != 0) {
            PlagMenuPrefs.saveBall((PlagMenuPrefs.ball + 1) % Balls.size)
        },
        Switch("COOLERS", R.drawable.ic_plag_sun, PlagMenuPrefs.cooling, cool),
        Switch("FECHAR", R.drawable.ic_close, false, onClose),
        Switch("SOM -", R.drawable.ic_arrow_back, false) { volume(AudioManager.ADJUST_LOWER) },
        Switch("SOM +", R.drawable.ic_sports_esports_filled, false) { volume(AudioManager.ADJUST_RAISE) },
        Switch("BRILHO MÁX", R.drawable.ic_plag_sun, false) { brightness(window, 1f) },
        Switch("BRILHO AUTO", R.drawable.ic_refresh, false) { brightness(window, -1f) },
        Switch("FECHA 3s", R.drawable.ic_close, closeAfter == 3) { AllSettings.plagMenuAutoClose.save(3) },
        Switch("NÃO FECHAR", R.drawable.ic_star_filled, closeAfter == 0) { AllSettings.plagMenuAutoClose.save(0) }
    )

    Box(
        Modifier
            .fillMaxSize()
            .zIndex(20f)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
    ) {
        //a touch inside a panel does not close the menu and restarts the automatic close
        val hold = Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = { touches++ })
        if (settings) {
            SettingsPage(
                tone, live, hold, muted, locked,
                record = record, meter = toggleMeter, lockHz = lockHz, turn = turn, cool = cool, mute = mute,
                onBack = { settings = false },
                onFullMenu = onFullMenu
            )
        } else {
            Dock(tone, live, fps, left, right, hold, cool, onClose)
        }
    }
}

// ------------------------------------------------------------------------------------------------ the dock

/** The outline of a wing: straight at the inner side, a long curve at the outer one */
private fun wingPath(size: Size, mirrored: Boolean): Path {
    val w = size.width
    val h = size.height
    fun x(value: Float) = if (mirrored) w - value * w else value * w
    return Path().apply {
        moveTo(x(0.34f), h * 0.02f)
        lineTo(x(0.92f), h * 0.02f)
        lineTo(x(1.00f), h * 0.14f)
        lineTo(x(0.92f), h * 0.98f)
        lineTo(x(0.10f), h * 0.98f)
        cubicTo(x(-0.02f), h * 0.95f, x(0.02f), h * 0.34f, x(0.34f), h * 0.02f)
        close()
    }
}

/** A line with light around it */
private fun DrawScope.glow(path: Path, tone: Tone) {
    drawPath(path, tone.a.copy(alpha = 0.10f), style = Stroke(12.dp.toPx()))
    drawPath(path, tone.a.copy(alpha = 0.22f), style = Stroke(6.dp.toPx()))
    drawPath(path, tone.lit, style = Stroke(1.8.dp.toPx()))
}

@Composable
private fun Wing(tone: Tone, mirrored: Boolean, level: Float, name: String, value: String, switches: List<Switch>) {
    val shape = remember(mirrored) {
        GenericShape { size, _ -> addPath(wingPath(size, mirrored)) }
    }
    Box(Modifier.size(width = 250.dp, height = 184.dp)) {
        Box(Modifier.fillMaxSize().clip(shape).background(tone.back))
        Canvas(Modifier.fillMaxSize()) {
            glow(wingPath(size, mirrored), tone)
            //the pieces along the curve: how full the measure is, from the bottom up
            val w = size.width
            val h = size.height
            fun point(t: Float): Offset {
                val u = 1f - t
                val px = u * u * u * 0.10f + 3f * u * u * t * -0.02f + 3f * u * t * t * 0.02f + t * t * t * 0.34f
                val py = u * u * u * 0.98f + 3f * u * u * t * 0.95f + 3f * u * t * t * 0.34f + t * t * t * 0.02f
                val x = px * w + 11.dp.toPx()
                return Offset(if (mirrored) w - x else x, py * h)
            }
            val count = 16
            for (i in 0 until count) {
                val from = 0.08f + i * 0.052f
                val lit = i < level.coerceIn(0f, 1f) * count
                drawLine(
                    if (lit) lerp(tone.b, tone.a, i / count.toFloat()) else Color(0x55FFFFFF),
                    point(from),
                    point(from + 0.032f),
                    strokeWidth = 7.dp.toPx()
                )
            }
        }
        Column(
            Modifier
                .align(if (mirrored) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val scroll = rememberScrollState()
            //a little of the third line shows, so it is seen that there is more below
            Column(
                Modifier.height(142.dp).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                switches.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { Round(it, tone) } }
                }
            }
            Text(
                if (scroll.value < scroll.maxValue) "▼ arraste" else "▲ arraste",
                color = tone.a,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column(
            Modifier
                .align(if (mirrored) Alignment.BottomEnd else Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(name, color = Faded, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** A round switch; lit, it has the colors of the layout and light around it */
@Composable
private fun Round(switch: Switch, tone: Tone) {
    Column(Modifier.width(50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            if (switch.on) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(tone.a.copy(alpha = 0.75f), Color.Transparent)), size.minDimension * 0.62f)
                }
            }
            Box(
                Modifier
                    .size(39.dp)
                    .clip(CircleShape)
                    .background(tone.tile)
                    .border(
                        if (switch.on) 2.dp else 1.dp,
                        if (switch.on) tone.a else Color.White.copy(alpha = 0.14f),
                        CircleShape
                    )
                    .clickable(onClick = switch.action),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(switch.icon), switch.label, tint = if (switch.on) tone.a else Ink, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            switch.label,
            color = if (switch.on) tone.a else Faded,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A cooler: five blades that turn while the coolers are on */
@Composable
private fun Cooler(on: Boolean, tone: Tone, size: Dp = 26.dp) {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) {
        var last = 0L
        while (on) {
            withFrameNanos { now ->
                if (last != 0L) angle = (angle + (now - last) / 1_000_000f * 0.6f) % 360f
                last = now
            }
        }
    }
    Canvas(Modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(if (on) tone.a else Color(0x66FFFFFF), radius * 0.96f, center, style = Stroke(1.5.dp.toPx()))
        rotate(angle, center) {
            for (i in 0 until 5) {
                rotate(i * 72f, center) {
                    drawOval(
                        if (on) tone.b else Color(0x88FFFFFF),
                        Offset(center.x - radius * 0.16f, center.y - radius * 0.82f),
                        Size(radius * 0.46f, radius * 0.7f)
                    )
                }
            }
        }
        drawCircle(Ink, radius * 0.18f, center)
    }
}

@Composable
private fun Core(tone: Tone, live: Live, fps: Int, hold: Modifier, cool: () -> Unit) {
    val free = AllSettings.perfSpeedCap.state
    val max = AllSettings.perfMaxFpsMode.state
    val mode = when {
        PlagMenuPrefs.cooling -> "COOL MODE"
        max -> "MAX MODE"
        free -> "FREE MODE"
        else -> "PLAG MODE"
    }
    val shape = remember {
        GenericShape { size, _ ->
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height * 0.16f)
            lineTo(size.width * 0.90f, size.height)
            lineTo(size.width * 0.10f, size.height)
            lineTo(0f, size.height * 0.16f)
            close()
        }
    }
    Column(
        Modifier
            .size(width = 200.dp, height = 196.dp)
            .clip(shape)
            .background(tone.back)
            .border(1.5.dp, tone.lit, shape)
            .then(hold),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val tab = CutCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
        Column(
            Modifier
                .clip(tab)
                .background(Brush.verticalGradient(listOf(tone.a, tone.a.copy(alpha = 0.35f))))
                .padding(horizontal = 34.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(mode, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(4) { Box(Modifier.size(width = 14.dp, height = 2.dp).background(Color.White)) }
            }
        }
        Text("${live.time}  |  ${percent(live.battery)}", color = Faded, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Cooler(PlagMenuPrefs.cooling, tone)
            Text(
                if (fps > 0) "$fps" else "—",
                style = TextStyle(
                    color = Ink,
                    fontSize = 50.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    shadow = Shadow(tone.a, Offset.Zero, 26f)
                ),
                maxLines = 1
            )
            Cooler(PlagMenuPrefs.cooling, tone)
        }
        Text("F P S", color = Faded, fontSize = 9.sp)
        Row {
            Text("PL", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            Text("A", color = tone.a, fontSize = 17.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            Text("GFPS", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        }
        val chip = CutCornerShape(10.dp)
        Text(
            if (PlagMenuPrefs.cooling) "COOLERS LIGADOS" else "COOLERS",
            color = if (PlagMenuPrefs.cooling) Color.White else tone.b,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .padding(top = 5.dp)
                .clip(chip)
                .background(if (PlagMenuPrefs.cooling) tone.lit else tone.tile)
                .clickable(onClick = cool)
                .padding(horizontal = 18.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun BoxScope.Dock(
    tone: Tone,
    live: Live,
    fps: Int,
    left: List<Switch>,
    right: List<Switch>,
    hold: Modifier,
    cool: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Sliders(tone, Modifier.width(520.dp).then(hold))
        val handle = CutCornerShape(topStart = 16.dp, topEnd = 16.dp)
        Text(
            "▼",
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(handle)
                .background(Brush.verticalGradient(listOf(tone.a, tone.a.copy(alpha = 0.4f))))
                .clickable(onClick = onClose)
                .padding(horizontal = 32.dp, vertical = 4.dp)
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Box(hold) { Wing(tone, false, live.cpu / 100f, "CPU", percent(live.cpu), left) }
            Core(tone, live, fps, hold, cool)
            val degrees = live.sample?.tempC?.takeIf { !it.isNaN() } ?: 0f
            Box(hold) { Wing(tone, true, degrees / 60f, "TEMP", live.temp, right) }
        }
    }
}

/** Brightness at one side and sound at the other */
@Composable
private fun Sliders(tone: Tone, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val window = remember(context) { context.activity()?.window }
    val top = remember { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1 }
    var volume by remember { mutableFloatStateOf((audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0) / top.toFloat()) }
    var light by remember { mutableFloatStateOf(window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.6f) }
    val colors = SliderDefaults.colors(thumbColor = tone.a, activeTrackColor = tone.a, inactiveTrackColor = Color(0x66FFFFFF))
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("BRILHO", color = Ink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Slider(
            value = light,
            onValueChange = { next ->
                light = next
                brightness(window, next.coerceIn(0.05f, 1f))
            },
            colors = colors,
            modifier = Modifier.weight(1f).height(28.dp)
        )
        Text("${(light * 100).roundToInt()}%", color = Faded, fontSize = 9.sp)
        Spacer(Modifier.width(36.dp))
        Text("${(volume * 100).roundToInt()}%", color = Faded, fontSize = 9.sp)
        Slider(
            value = volume,
            onValueChange = {
                volume = it
                runCatching { audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (it * top).roundToInt(), 0) }
            },
            colors = colors,
            modifier = Modifier.weight(1f).height(28.dp)
        )
        Text("SOM", color = Ink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------------------------------------ the settings page

@Composable
private fun Header(text: String, tone: Tone) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(tone.a.copy(alpha = 0.30f), Color.Transparent)))
            .height(26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(tone.a))
        Text(
            text,
            color = Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

@Composable
private fun Big(text: String, tone: Tone, on: Boolean, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (on) tone.lit else tone.tile)
            .border(1.dp, Color.White.copy(alpha = if (on) 0.55f else 0.12f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Buttons three in a line */
@Composable
private fun Three(items: List<Triple<String, Boolean, () -> Unit>>, tone: Tone) {
    items.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (name, on, action) -> Big(name, tone, on, Modifier.weight(1f), action) }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun BoxScope.SettingsPage(
    tone: Tone,
    live: Live,
    hold: Modifier,
    muted: Boolean,
    locked: Boolean,
    record: () -> Unit,
    meter: () -> Unit,
    lockHz: () -> Unit,
    turn: () -> Unit,
    cool: () -> Unit,
    mute: () -> Unit,
    onBack: () -> Unit,
    onFullMenu: () -> Unit
) {
    var page by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .align(Alignment.CenterStart)
            .padding(6.dp)
            .width(430.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(tone.back)
            .border(2.dp, tone.lit, shape)
            .then(hold)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f)) {
                Text("PL", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
                Text("A", color = tone.a, fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
                Text("GFPS", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            }
            Text(
                percent(live.battery),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.border(1.5.dp, tone.a, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp)
            )
            Text("  ${live.time}", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        }
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(tone.lit))
        Row(Modifier.weight(1f)) {
            Column(
                Modifier.width(84.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(tone.tile).border(1.5.dp, tone.a, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(width = 14.dp, height = 2.5.dp).background(Color.White))
                }
                listOf(
                    "Básico" to R.drawable.ic_dashboard_outlined,
                    "Bolinha" to R.drawable.ic_star_filled,
                    "Tela" to R.drawable.ic_photo_library_outlined,
                    "Som" to R.drawable.ic_sports_esports_filled,
                    "Launcher" to R.drawable.ic_settings_filled
                ).forEachIndexed { index, (name, icon) ->
                    val selected = page == index
                    Column(
                        Modifier.fillMaxWidth().clickable { page = index }.padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) tone.a.copy(alpha = 0.28f) else Color.Transparent)
                                .border(1.5.dp, if (selected) tone.a else Color.Transparent, RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(icon), name, tint = if (selected) Ink else Faded, modifier = Modifier.size(19.dp))
                        }
                        Text(name, color = if (selected) Ink else Faded, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (page) {
                    0 -> {
                        val free = AllSettings.perfSpeedCap.state
                        val max = AllSettings.perfMaxFpsMode.state
                        Header("DESEMPENHO", tone)
                        Big("FPS livre (SpeedCap)*", tone, free) { AllSettings.perfSpeedCap.save(!free) }
                        Big("Modo FPS máximo*", tone, max) { AllSettings.perfMaxFpsMode.save(!max) }
                        Big("Registrar travadas", tone, AntiStutter.phase == AntiStutter.Phase.RECORDING, onClick = record)
                        Text("* vale a partir do próximo jogo", color = Faded, fontSize = 9.sp)
                        Header("MEDIDORES", tone)
                        val ram = AllSettings.statsRam.state
                        val battery = AllSettings.statsBattery.state
                        val cpu = AllSettings.statsCpu.state
                        val gpu = AllSettings.statsGpu.state
                        val temp = AllSettings.statsTemp.state
                        Three(
                            listOf(
                                Triple("RAM", ram, { AllSettings.statsRam.save(!ram) }),
                                Triple("Bateria", battery, { AllSettings.statsBattery.save(!battery) }),
                                Triple("CPU", cpu, { AllSettings.statsCpu.save(!cpu) }),
                                Triple("GPU", gpu, { AllSettings.statsGpu.save(!gpu) }),
                                Triple("Temperatura", temp, { AllSettings.statsTemp.save(!temp) }),
                                Triple("Todos", ram && battery && cpu && gpu && temp, meter)
                            ),
                            tone
                        )
                    }
                    1 -> {
                        Header("BOLINHA DO MENU", tone)
                        Balls.forEachIndexed { index, name ->
                            Big(name, tone, PlagMenuPrefs.ball == index) { PlagMenuPrefs.saveBall(index) }
                        }
                        if (PlagMenuPrefs.ball != 0) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                PlagBallFace(PlagMenuPrefs.ball, false, 52.dp, 120)
                            }
                        }
                    }
                    2 -> {
                        Header("TELA", tone)
                        Sliders(tone, Modifier.fillMaxWidth())
                        Big("Travar na maior taxa (Hz)", tone, PlagMenuPrefs.lockHz, onClick = lockHz)
                        Big("Travar giro da tela", tone, locked, onClick = turn)
                        Big("Coolers: 60 Hz e menos brilho", tone, PlagMenuPrefs.cooling, onClick = cool)
                    }
                    3 -> {
                        Header("SOM", tone)
                        Sliders(tone, Modifier.fillMaxWidth())
                        Big("Silenciar o jogo", tone, muted, onClick = mute)
                    }
                    else -> {
                        Header("CONFIGURAÇÕES DO LAUNCHER", tone)
                        Big("Abrir as configurações do Launcher", tone, true, onClick = onFullMenu)
                        Text(
                            "Controles, mouse, teclado, gestos, desempenho, gravação e sair do jogo.",
                            color = Faded,
                            fontSize = 10.sp
                        )
                        Header("FECHAR O MENU SOZINHO", tone)
                        val close = AllSettings.plagMenuAutoClose.state
                        Three(
                            CloseTimes.map { seconds ->
                                Triple(if (seconds == 0) "Nunca" else "${seconds}s", close == seconds, { AllSettings.plagMenuAutoClose.save(seconds) })
                            },
                            tone
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ the floating button

/** The other looks of the floating button (the first one, the Minecraft block, is drawn by GameBall) */
@Composable
fun PlagBallFace(style: Int, opened: Boolean, size: Dp, fps: Int) {
    val accent = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    when (style) {
        //a ring that fills with the FPS
        1 -> Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = this.size.minDimension * 0.1f
                val corner = Offset(stroke, stroke)
                val box = Size(this.size.width - stroke * 2f, this.size.height - stroke * 2f)
                drawCircle(Color(0xE60C0E1A))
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
                .background(Brush.verticalGradient(listOf(second, Color.White, accent, second)))
                .border(1.dp, Color.Black.copy(alpha = 0.6f), CircleShape)
        )
        //a neon hexagon
        else -> Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = this.size.minDimension / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val hexagon = Path().apply {
                    moveTo(cx, cy - radius * 0.92f)
                    lineTo(cx + radius * 0.8f, cy - radius * 0.46f)
                    lineTo(cx + radius * 0.8f, cy + radius * 0.46f)
                    lineTo(cx, cy + radius * 0.92f)
                    lineTo(cx - radius * 0.8f, cy + radius * 0.46f)
                    lineTo(cx - radius * 0.8f, cy - radius * 0.46f)
                    close()
                }
                drawPath(hexagon, Color(0xE60C0E1A))
                drawPath(hexagon, accent.copy(alpha = 0.35f), style = Stroke(radius * 0.22f))
                drawPath(hexagon, if (opened) Color.White else accent, style = Stroke(radius * 0.08f))
            }
            Text("P", color = Ink, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
        }
    }
}
