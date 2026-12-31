/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * The menu of the game: a glowing dock at the bottom centre (two curved wings of switches around the FPS), a side
 * page with categories, and a crosshair over the game. The colors are the ones of the layout of the launcher.
 * The icons are drawn here.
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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

/** What the player chose in the menu, and what it switched in this session */
object PlagMenuPrefs {
    private fun store(): MMKV = MMKV.mmkvWithID("plag_menu", MMKV.MULTI_PROCESS_MODE)
    private fun read(key: String, default: Int): Int = runCatching { store().decodeInt(key, default) }.getOrDefault(default)
    private fun write(key: String, value: Int) {
        runCatching { store().encode(key, value) }
    }

    var ball by mutableIntStateOf(read("ball", 0))
        private set
    var cross by mutableIntStateOf(read("cross", 0))
        private set
    var crossSize by mutableIntStateOf(read("crossSize", 1))
        private set
    var crossColor by mutableIntStateOf(read("crossColor", 0))
        private set
    var cooling by mutableStateOf(false)
    var lockHz by mutableStateOf(false)

    fun saveBall(value: Int) {
        ball = value
        write("ball", value)
    }

    fun saveCross(value: Int) {
        cross = value
        write("cross", value)
    }

    fun saveCrossSize(value: Int) {
        crossSize = value
        write("crossSize", value)
    }

    fun saveCrossColor(value: Int) {
        crossColor = value
        write("crossColor", value)
    }
}

private val Balls = listOf("Minecraft", "Anel Turbo", "Alça", "Hexágono")
private val Crosses = listOf("Nenhuma", "Cruz", "Ponto", "Círculo")
private val CrossSizes = listOf("Pequena", "Média", "Grande")
private val CrossColors = listOf("Branca", "Do tema", "Verde", "Amarela")
private val CloseTimes = listOf(0, 3, 6, 10)
private val Ink = Color(0xFFF2F3FF)
private val Faded = Color(0xFF9BA0C6)
private val Night = Color(0xFF0B0D1C)

private enum class Glyph {
    BOLT, GAUGE, LOCK, TARGET, PULSE, TURN, CROSS, SPEAKER, FAN, GRID, ROCKET, CLOSE, SUN, AUTO,
    PAD, SCREEN, NOTE, GEAR, BALL, CHIP, DROP, BATTERY, CHEVRON
}

/** The two colors of the layout of the launcher, and the backs made from them */
private class Tone(val a: Color, val b: Color) {
    val back = Brush.verticalGradient(listOf(lerp(Night, a, 0.22f).copy(alpha = 0.96f), lerp(Night, b, 0.06f).copy(alpha = 0.97f)))
    val tile = Brush.verticalGradient(listOf(lerp(Night, b, 0.28f), lerp(Night, a, 0.08f)))
    val lit = Brush.linearGradient(listOf(a, b))
    val head = Brush.verticalGradient(listOf(a, a.copy(alpha = 0.25f)))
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
    val degrees get() = sample?.tempC?.takeIf { !it.isNaN() } ?: 0f
    val temp: String get() = if (degrees > 0f) "${degrees.roundToInt()}°" else "—"
}

private fun percent(value: Int) = if (value < 0) "—" else "$value%"

private class Switch(val label: String, val glyph: Glyph, val on: Boolean, val action: () -> Unit)

/** What the switches of the menu do, shared by the dock and by the side page */
private class Actions(
    val free: () -> Unit,
    val max: () -> Unit,
    val meter: () -> Unit,
    val record: () -> Unit,
    val lockHz: () -> Unit,
    val turn: () -> Unit,
    val cool: () -> Unit,
    val mute: () -> Unit,
    val cross: () -> Unit,
    val full: () -> Unit,
    val close: () -> Unit
)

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

// ------------------------------------------------------------------------------------------------ entry points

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

/** The crosshair over the game (it never takes a touch) and, when it is open, the menu */
@Composable
fun PlagQuickMenu(visible: Boolean, fps: Int, onClose: () -> Unit, onFullMenu: () -> Unit) {
    val tone = tone()
    CrosshairOverlay(tone)
    if (visible) MenuBody(tone, fps, onClose, onFullMenu)
}

@Composable
private fun CrosshairOverlay(tone: Tone) {
    val shape = PlagMenuPrefs.cross
    if (shape == 0) return
    val color = when (PlagMenuPrefs.crossColor) {
        1 -> tone.a
        2 -> Color(0xFF39FF6A)
        3 -> Color(0xFFFFE93B)
        else -> Color.White
    }
    val size = when (PlagMenuPrefs.crossSize) {
        0 -> 14.dp
        2 -> 30.dp
        else -> 21.dp
    }
    Box(Modifier.fillMaxSize().zIndex(19f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val c = center
            val r = this.size.minDimension / 2f
            val line = 2.dp.toPx()
            when (shape) {
                1 -> {
                    for ((from, to) in listOf(-1f to -0.35f, 0.35f to 1f)) {
                        drawLine(color, Offset(c.x + r * from, c.y), Offset(c.x + r * to, c.y), line)
                        drawLine(color, Offset(c.x, c.y + r * from), Offset(c.x, c.y + r * to), line)
                    }
                }
                2 -> drawCircle(color, r * 0.28f, c)
                else -> {
                    drawCircle(color, r * 0.75f, c, style = Stroke(line))
                    drawCircle(color, line * 0.8f, c)
                }
            }
        }
    }
}

@Composable
private fun MenuBody(tone: Tone, fps: Int, onClose: () -> Unit, onFullMenu: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.activity() }
    val window = activity?.window
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val fastest = remember(view) { view.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f }

    var page by remember { mutableIntStateOf(-1) }
    var touches by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED) }
    var muted by remember { mutableStateOf(audio?.isStreamMute(AudioManager.STREAM_MUSIC) == true) }

    val closeAfter = AllSettings.plagMenuAutoClose.state
    LaunchedEffect(closeAfter, touches, page) {
        if (closeAfter > 0 && page < 0) {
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

    val actions = Actions(
        free = { AllSettings.perfSpeedCap.save(!free) },
        max = { AllSettings.perfMaxFpsMode.save(!max) },
        meter = {
            val next = !ram
            AllSettings.statsRam.save(next)
            AllSettings.statsBattery.save(next)
            AllSettings.statsCpu.save(next)
            AllSettings.statsGpu.save(next)
            AllSettings.statsTemp.save(next)
        },
        record = {
            if (AntiStutter.available) {
                AntiStutter.startRecording()
                onClose()
            }
        },
        lockHz = {
            PlagMenuPrefs.lockHz = !PlagMenuPrefs.lockHz
            applyScreen(window, fastest)
        },
        turn = {
            locked = !locked
            activity?.requestedOrientation =
                if (locked) ActivityInfo.SCREEN_ORIENTATION_LOCKED else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        },
        cool = {
            PlagMenuPrefs.cooling = !PlagMenuPrefs.cooling
            //leaving the coolers gives the brightness of the phone back
            if (!PlagMenuPrefs.cooling) brightness(window, -1f)
            applyScreen(window, fastest)
        },
        mute = {
            muted = !muted
            runCatching {
                audio?.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                    0
                )
            }
        },
        cross = { PlagMenuPrefs.saveCross((PlagMenuPrefs.cross + 1) % Crosses.size) },
        full = onFullMenu,
        close = onClose
    )

    //three in a line; two lines are seen, the others come up when the finger drags the side
    val left = listOf(
        Switch("FPS LIVRE*", Glyph.BOLT, free, actions.free),
        Switch("MEDIDOR", Glyph.GAUGE, ram, actions.meter),
        Switch("TRAVAR HZ", Glyph.LOCK, PlagMenuPrefs.lockHz, actions.lockHz),
        Switch("MÁXIMO*", Glyph.TARGET, max, actions.max),
        Switch("TRAVADAS", Glyph.PULSE, recording, actions.record),
        Switch("GIRO", Glyph.TURN, locked, actions.turn),
        Switch("RAM", Glyph.CHIP, ram) { AllSettings.statsRam.save(!ram) },
        Switch("BATERIA", Glyph.BATTERY, battery) { AllSettings.statsBattery.save(!battery) },
        Switch("CPU", Glyph.CHIP, cpu) { AllSettings.statsCpu.save(!cpu) },
        Switch("GPU", Glyph.GRID, gpu) { AllSettings.statsGpu.save(!gpu) },
        Switch("TEMP", Glyph.DROP, temp) { AllSettings.statsTemp.save(!temp) },
        Switch("BOLINHA", Glyph.BALL, PlagMenuPrefs.ball != 0) { PlagMenuPrefs.saveBall((PlagMenuPrefs.ball + 1) % Balls.size) }
    )
    val right = listOf(
        Switch("MIRA", Glyph.CROSS, PlagMenuPrefs.cross != 0, actions.cross),
        Switch("SILENCIAR", Glyph.SPEAKER, muted, actions.mute),
        Switch("RESFRIAR", Glyph.FAN, PlagMenuPrefs.cooling, actions.cool),
        Switch("PAINEL", Glyph.GRID, false) { page = 0 },
        Switch("CONTROLES", Glyph.PAD, false) { page = 1 },
        Switch("FECHAR", Glyph.CLOSE, false, actions.close),
        Switch("DESEMPENHO", Glyph.ROCKET, false) { page = 0 },
        Switch("TELA", Glyph.SCREEN, false) { page = 3 },
        Switch("BRILHO MÁX", Glyph.SUN, false) { brightness(window, 1f) },
        Switch("BRILHO AUTO", Glyph.AUTO, false) { brightness(window, -1f) },
        Switch("SOM", Glyph.NOTE, false) { page = 4 },
        Switch("LAUNCHER", Glyph.GEAR, false, actions.full)
    )

    Box(
        Modifier
            .fillMaxSize()
            .zIndex(20f)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClose)
    ) {
        //a touch inside a panel does not close the menu and restarts the automatic close
        val hold = Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = { touches++ })
        if (page >= 0) {
            SidePage(tone, live, hold, page, muted, locked, actions, onPage = { page = it })
        } else {
            Dock(tone, live, fps, left, right, hold, actions)
        }
    }
}

// ------------------------------------------------------------------------------------------------ icons

private fun DrawScope.glyph(kind: Glyph, color: Color) {
    val s = size.minDimension
    val pen = Stroke(s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(s * x, s * y)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), pen.width, StrokeCap.Round)
    fun shape(vararg points: Pair<Float, Float>, close: Boolean = true) {
        val path = Path()
        points.forEachIndexed { index, (x, y) -> if (index == 0) path.moveTo(s * x, s * y) else path.lineTo(s * x, s * y) }
        if (close) path.close()
        drawPath(path, color, style = pen)
    }
    fun ring(x: Float, y: Float, r: Float) = drawCircle(color, s * r, p(x, y), style = pen)
    fun box(x: Float, y: Float, w: Float, h: Float) =
        drawRoundRect(color, p(x, y), Size(s * w, s * h), CornerRadius(s * 0.08f), style = pen)

    when (kind) {
        Glyph.BOLT -> shape(0.58f to 0.08f, 0.24f to 0.56f, 0.48f to 0.56f, 0.40f to 0.92f, 0.76f to 0.42f, 0.52f to 0.42f)
        Glyph.GAUGE -> {
            drawArc(color, 150f, 240f, false, p(0.12f, 0.16f), Size(s * 0.76f, s * 0.76f), style = pen)
            line(0.5f, 0.54f, 0.68f, 0.36f)
        }
        Glyph.LOCK -> {
            box(0.2f, 0.44f, 0.6f, 0.44f)
            drawArc(color, 180f, 180f, false, p(0.32f, 0.14f), Size(s * 0.36f, s * 0.44f), style = pen)
            line(0.32f, 0.36f, 0.32f, 0.44f)
            line(0.68f, 0.36f, 0.68f, 0.44f)
        }
        Glyph.TARGET -> {
            ring(0.5f, 0.5f, 0.38f)
            ring(0.5f, 0.5f, 0.16f)
        }
        Glyph.PULSE -> shape(0.08f to 0.52f, 0.28f to 0.52f, 0.40f to 0.22f, 0.58f to 0.80f, 0.70f to 0.52f, 0.92f to 0.52f, close = false)
        Glyph.TURN -> {
            drawArc(color, 40f, 280f, false, p(0.18f, 0.18f), Size(s * 0.64f, s * 0.64f), style = pen)
            shape(0.62f to 0.20f, 0.80f to 0.28f, 0.82f to 0.08f, close = false)
        }
        Glyph.CROSS -> {
            ring(0.5f, 0.5f, 0.26f)
            line(0.5f, 0.06f, 0.5f, 0.32f)
            line(0.5f, 0.68f, 0.5f, 0.94f)
            line(0.06f, 0.5f, 0.32f, 0.5f)
            line(0.68f, 0.5f, 0.94f, 0.5f)
        }
        Glyph.SPEAKER -> {
            shape(0.12f to 0.38f, 0.30f to 0.38f, 0.52f to 0.18f, 0.52f to 0.82f, 0.30f to 0.62f, 0.12f to 0.62f)
            line(0.66f, 0.40f, 0.88f, 0.62f)
            line(0.88f, 0.40f, 0.66f, 0.62f)
        }
        Glyph.FAN -> {
            for (i in 0 until 4) rotate(i * 90f, center) {
                drawOval(color, p(0.45f, 0.08f), Size(s * 0.26f, s * 0.36f), style = pen)
            }
        }
        Glyph.GRID -> {
            box(0.14f, 0.14f, 0.30f, 0.30f)
            box(0.56f, 0.14f, 0.30f, 0.30f)
            box(0.14f, 0.56f, 0.30f, 0.30f)
            box(0.56f, 0.56f, 0.30f, 0.30f)
        }
        Glyph.ROCKET -> {
            shape(0.50f to 0.08f, 0.68f to 0.36f, 0.66f to 0.70f, 0.34f to 0.70f, 0.32f to 0.36f)
            line(0.34f, 0.56f, 0.20f, 0.84f)
            line(0.66f, 0.56f, 0.80f, 0.84f)
            line(0.5f, 0.78f, 0.5f, 0.94f)
        }
        Glyph.CLOSE -> {
            line(0.24f, 0.24f, 0.76f, 0.76f)
            line(0.76f, 0.24f, 0.24f, 0.76f)
        }
        Glyph.SUN -> {
            ring(0.5f, 0.5f, 0.18f)
            for (i in 0 until 8) rotate(i * 45f, center) { line(0.5f, 0.08f, 0.5f, 0.20f) }
        }
        Glyph.AUTO -> shape(0.20f to 0.84f, 0.50f to 0.14f, 0.80f to 0.84f, 0.66f to 0.56f, 0.34f to 0.56f, close = false)
        Glyph.PAD -> {
            box(0.08f, 0.28f, 0.84f, 0.46f)
            line(0.22f, 0.51f, 0.40f, 0.51f)
            line(0.31f, 0.42f, 0.31f, 0.60f)
            drawCircle(color, s * 0.055f, p(0.66f, 0.45f))
            drawCircle(color, s * 0.055f, p(0.76f, 0.57f))
        }
        Glyph.SCREEN -> {
            box(0.10f, 0.18f, 0.80f, 0.52f)
            line(0.50f, 0.72f, 0.50f, 0.86f)
            line(0.32f, 0.86f, 0.68f, 0.86f)
        }
        Glyph.NOTE -> {
            ring(0.30f, 0.74f, 0.12f)
            ring(0.72f, 0.66f, 0.12f)
            line(0.42f, 0.74f, 0.42f, 0.20f)
            line(0.84f, 0.66f, 0.84f, 0.12f)
            line(0.42f, 0.20f, 0.84f, 0.12f)
        }
        Glyph.GEAR -> {
            ring(0.5f, 0.5f, 0.24f)
            for (i in 0 until 8) rotate(i * 45f, center) { line(0.5f, 0.10f, 0.5f, 0.24f) }
        }
        Glyph.BALL -> {
            ring(0.5f, 0.5f, 0.36f)
            drawCircle(color, s * 0.13f, p(0.5f, 0.5f))
        }
        Glyph.CHIP -> {
            box(0.26f, 0.26f, 0.48f, 0.48f)
            for (x in listOf(0.36f, 0.5f, 0.64f)) {
                line(x, 0.08f, x, 0.22f)
                line(x, 0.78f, x, 0.92f)
            }
        }
        Glyph.DROP -> {
            drawArc(color, -20f, 220f, false, p(0.26f, 0.40f), Size(s * 0.48f, s * 0.48f), style = pen)
            shape(0.27f to 0.56f, 0.50f to 0.10f, 0.73f to 0.56f, close = false)
        }
        Glyph.BATTERY -> {
            box(0.12f, 0.30f, 0.68f, 0.40f)
            line(0.90f, 0.42f, 0.90f, 0.58f)
            drawRect(color, p(0.22f, 0.40f), Size(s * 0.30f, s * 0.20f))
        }
        Glyph.CHEVRON -> shape(0.22f to 0.38f, 0.50f to 0.64f, 0.78f to 0.38f, close = false)
    }
}

@Composable
private fun Icon(kind: Glyph, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) { glyph(kind, color) }
}

// ------------------------------------------------------------------------------------------------ the dock

/** A slider with a thin track and a six-sided knob */
@Composable
private fun HexSlider(value: Float, tone: Tone, modifier: Modifier, onValue: (Float) -> Unit) {
    val change by rememberUpdatedState(onValue)
    Canvas(
        modifier
            .height(28.dp)
            .pointerInput(Unit) { detectTapGestures { change((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { pointer, _ ->
                    pointer.consume()
                    change((pointer.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val y = size.height / 2f
        val x = (value.coerceIn(0f, 1f) * size.width).coerceIn(12.dp.toPx(), size.width - 12.dp.toPx())
        drawLine(Color(0x44FFFFFF), Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
        drawLine(tone.a.copy(alpha = 0.3f), Offset(0f, y), Offset(x, y), 9.dp.toPx(), StrokeCap.Round)
        drawLine(tone.a, Offset(0f, y), Offset(x, y), 3.dp.toPx(), StrokeCap.Round)
        drawCircle(Brush.radialGradient(listOf(tone.a.copy(alpha = 0.8f), Color.Transparent), Offset(x, y), 20.dp.toPx()), 20.dp.toPx(), Offset(x, y))
        val r = 11.dp.toPx()
        val knob = Path().apply {
            for (i in 0 until 6) {
                val angle = Math.toRadians(60.0 * i - 90.0)
                val px = x + cos(angle).toFloat() * r
                val py = y + sin(angle).toFloat() * r
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(knob, tone.a)
        drawCircle(Color.White, 3.5.dp.toPx(), Offset(x, y))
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
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("BRILHO", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
        HexSlider(light, tone, Modifier.weight(1f)) { next ->
            light = next
            brightness(window, next.coerceIn(0.05f, 1f))
        }
        Text("${(light * 100).roundToInt()}%", color = Faded, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(30.dp))
        Text("${(volume * 100).roundToInt()}%", color = Faded, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        HexSlider(volume, tone, Modifier.weight(1f)) { next ->
            volume = next
            runCatching { audio?.setStreamVolume(AudioManager.STREAM_MUSIC, (next * top).roundToInt(), 0) }
        }
        Text("SOM", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
    }
}

/** The outline of a wing: straight at the inner side, a long curve at the outer one */
private fun wingPath(size: Size, mirrored: Boolean, inset: Float = 0f): Path {
    val w = size.width - inset * 2f
    val h = size.height - inset * 2f
    fun x(value: Float) = inset + if (mirrored) w - value * w else value * w
    fun y(value: Float) = inset + value * h
    return Path().apply {
        moveTo(x(0.36f), y(0f))
        lineTo(x(0.91f), y(0f))
        lineTo(x(1f), y(0.13f))
        lineTo(x(0.91f), y(1f))
        lineTo(x(0.11f), y(1f))
        cubicTo(x(-0.02f), y(0.97f), x(0f), y(0.34f), x(0.36f), y(0f))
        close()
    }
}

/** A line with light around it */
private fun DrawScope.glow(path: Path, tone: Tone) {
    drawPath(path, tone.a.copy(alpha = 0.09f), style = Stroke(16.dp.toPx()))
    drawPath(path, tone.a.copy(alpha = 0.20f), style = Stroke(8.dp.toPx()))
    drawPath(path, tone.lit, style = Stroke(2.dp.toPx()))
}

@Composable
private fun Wing(tone: Tone, mirrored: Boolean, level: Float, name: String, value: String, switches: List<Switch>) {
    val shape = remember(mirrored) { GenericShape { size, _ -> addPath(wingPath(size, mirrored)) } }
    Box(Modifier.size(width = 252.dp, height = 186.dp)) {
        Box(Modifier.fillMaxSize().clip(shape).background(tone.back))
        Canvas(Modifier.fillMaxSize()) {
            glow(wingPath(size, mirrored), tone)
            drawPath(wingPath(size, mirrored, 7.dp.toPx()), tone.a.copy(alpha = 0.28f), style = Stroke(1.dp.toPx()))
            val w = size.width
            val h = size.height
            //a light bar at the top and one at the inner side
            fun x(v: Float) = if (mirrored) w - v * w else v * w
            drawLine(tone.a, Offset(x(0.46f), 0f), Offset(x(0.80f), 0f), 4.dp.toPx(), StrokeCap.Round)
            drawLine(tone.a, Offset(x(0.985f), h * 0.24f), Offset(x(0.945f), h * 0.68f), 3.dp.toPx(), StrokeCap.Round)
            //the pieces along the curve: how full the measure is, from the bottom up
            fun point(t: Float): Offset {
                val u = 1f - t
                val px = u * u * u * 0.11f + 3f * u * u * t * -0.02f + 3f * u * t * t * 0f + t * t * t * 0.36f
                val py = u * u * u * 1f + 3f * u * u * t * 0.97f + 3f * u * t * t * 0.34f
                val at = px * w + 13.dp.toPx()
                return Offset(if (mirrored) w - at else at, py * h)
            }
            val count = 15
            for (i in 0 until count) {
                val from = 0.09f + i * 0.055f
                val lit = i < level.coerceIn(0f, 1f) * count
                val color = if (lit) lerp(tone.b, tone.a, i / count.toFloat()) else Color(0x40FFFFFF)
                drawLine(color, point(from), point(from + 0.036f), strokeWidth = 9.dp.toPx())
            }
        }
        Column(
            Modifier
                .align(if (mirrored) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val scroll = rememberScrollState()
            Column(Modifier.height(140.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                switches.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        //the three go up towards the inner side, following the curve of the wing
                        val order = if (mirrored) row.reversed() else row
                        order.forEachIndexed { index, switch ->
                            val rise = if (mirrored) index else 2 - index
                            Box(Modifier.offset(y = (rise * 5).dp)) { Round(switch, tone) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Text(
                if (scroll.value < scroll.maxValue) "▼" else "▲",
                color = tone.a,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black
            )
        }
        Column(
            Modifier
                .align(if (mirrored) Alignment.BottomEnd else Alignment.BottomStart)
                .padding(horizontal = 18.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(name, color = Faded, fontSize = 9.sp, fontWeight = FontWeight.Black)
            Text(value, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** A round switch; lit, it has the colors of the layout and light around it */
@Composable
private fun Round(switch: Switch, tone: Tone) {
    Column(Modifier.width(50.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                if (switch.on) {
                    drawCircle(Brush.radialGradient(listOf(tone.a.copy(alpha = 0.8f), Color.Transparent)), size.minDimension * 0.66f)
                }
                drawCircle(Color.Black.copy(alpha = 0.35f), size.minDimension * 0.46f, Offset(center.x, center.y + 2.dp.toPx()))
            }
            Box(
                Modifier
                    .size(39.dp)
                    .clip(CircleShape)
                    .background(tone.tile)
                    .border(
                        if (switch.on) 2.dp else 1.dp,
                        if (switch.on) tone.a else Color.White.copy(alpha = 0.16f),
                        CircleShape
                    )
                    .clickable(onClick = switch.action),
                contentAlignment = Alignment.Center
            ) {
                Icon(switch.glyph, if (switch.on) tone.a else Ink, 20.dp)
            }
        }
        Text(
            switch.label,
            color = if (switch.on) tone.a else Faded,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A cooler: blades that turn while the coolers are on */
@Composable
private fun Cooler(on: Boolean, tone: Tone) {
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
    Canvas(Modifier.size(24.dp)) {
        drawCircle(if (on) tone.a else Color(0x55FFFFFF), size.minDimension * 0.48f, style = Stroke(1.5.dp.toPx()))
        rotate(angle, center) {
            scale(0.8f, center) { glyph(Glyph.FAN, if (on) tone.b else Color(0x99FFFFFF)) }
        }
    }
}

@Composable
private fun Core(tone: Tone, live: Live, fps: Int, hold: Modifier, actions: Actions) {
    val free = AllSettings.perfSpeedCap.state
    val max = AllSettings.perfMaxFpsMode.state
    val cooling = PlagMenuPrefs.cooling
    val mode = when {
        cooling -> "RESFRIANDO"
        max -> "PERFORMANCE"
        free -> "FPS LIVRE"
        else -> "EQUILÍBRIO"
    }
    val level = when {
        cooling -> 1
        max -> 4
        free -> 3
        else -> 2
    }
    val shape = remember {
        GenericShape { size, _ ->
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height * 0.14f)
            lineTo(size.width * 0.89f, size.height * 0.95f)
            lineTo(size.width * 0.80f, size.height)
            lineTo(size.width * 0.20f, size.height)
            lineTo(size.width * 0.11f, size.height * 0.95f)
            lineTo(0f, size.height * 0.14f)
            close()
        }
    }
    Column(
        Modifier
            .size(width = 196.dp, height = 198.dp)
            .clip(shape)
            .background(tone.back)
            .border(2.dp, tone.lit, shape)
            .then(hold),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        //the tab of the mode: it changes the mode when touched
        val tab = CutCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
        Column(
            Modifier
                .width(176.dp)
                .clip(tab)
                .background(tone.head)
                .clickable {
                    when {
                        !free && !max -> actions.free()
                        free && !max -> actions.max()
                        else -> {
                            if (free) actions.free()
                            actions.max()
                        }
                    }
                }
                .padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(mode, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, letterSpacing = 1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 1..4) Box(Modifier.size(width = 15.dp, height = 2.5.dp).background(Color.White.copy(alpha = if (i <= level) 1f else 0.3f)))
            }
        }
        Text("${live.time}  |  ${percent(live.battery)}", color = Faded, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
        Text(
            if (fps > 0) "$fps" else "—",
            style = TextStyle(
                color = Ink,
                fontSize = 58.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                shadow = Shadow(tone.a, Offset.Zero, 34f)
            ),
            maxLines = 1
        )
        Text("F P S", color = Faded, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        val chip = CutCornerShape(12.dp)
        Row(
            Modifier
                .padding(top = 9.dp)
                .clip(chip)
                .background(if (cooling) tone.lit else tone.tile)
                .clickable(onClick = actions.cool)
                .padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Cooler(cooling, tone)
            Text("COOLERS", color = if (cooling) Color.White else tone.b, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Cooler(cooling, tone)
        }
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
    actions: Actions
) {
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Sliders(tone, Modifier.width(540.dp).then(hold))
        val handle = remember {
            GenericShape { size, _ ->
                moveTo(size.width * 0.18f, 0f)
                lineTo(size.width * 0.82f, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
        }
        Box(
            Modifier
                .size(width = 92.dp, height = 22.dp)
                .clip(handle)
                .background(tone.head)
                .clickable(onClick = actions.close),
            contentAlignment = Alignment.Center
        ) {
            Icon(Glyph.CHEVRON, Color.White, 18.dp)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Box(hold) { Wing(tone, false, live.cpu / 100f, "CPU", percent(live.cpu), left) }
            Core(tone, live, fps, hold, actions)
            Box(hold) { Wing(tone, true, live.degrees / 60f, "TEMP", live.temp, right) }
        }
    }
}

// ------------------------------------------------------------------------------------------------ the side page

@Composable
private fun Header(text: String, tone: Tone) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(tone.a.copy(alpha = 0.34f), Color.Transparent)))
            .height(27.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(tone.a))
        Text(
            text,
            color = Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = 1.5.sp,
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
            .border(1.dp, Color.White.copy(alpha = if (on) 0.6f else 0.13f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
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

private val Pages = listOf(
    "Desempenho" to Glyph.ROCKET,
    "Controles" to Glyph.PAD,
    "Mira" to Glyph.CROSS,
    "Tela" to Glyph.SCREEN,
    "Som" to Glyph.NOTE,
    "Launcher" to Glyph.GEAR
)

@Composable
private fun BoxScope.SidePage(
    tone: Tone,
    live: Live,
    hold: Modifier,
    page: Int,
    muted: Boolean,
    locked: Boolean,
    actions: Actions,
    onPage: (Int) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .align(Alignment.CenterStart)
            .padding(6.dp)
            .width(432.dp)
            .fillMaxHeight()
            .clip(shape)
            .background(tone.back)
            .border(2.dp, tone.lit, shape)
            .then(hold)
    ) {
        //the inner line that steps down under the title
        Canvas(Modifier.fillMaxSize()) {
            val path = Path().apply {
                moveTo(14.dp.toPx(), size.height * 0.30f)
                lineTo(14.dp.toPx(), 34.dp.toPx())
                lineTo(36.dp.toPx(), 10.dp.toPx())
                lineTo(size.width * 0.44f, 10.dp.toPx())
                lineTo(size.width * 0.50f, 48.dp.toPx())
                lineTo(size.width - 14.dp.toPx(), 48.dp.toPx())
            }
            drawPath(path, tone.a.copy(alpha = 0.2f), style = Stroke(6.dp.toPx()))
            drawPath(path, tone.a.copy(alpha = 0.75f), style = Stroke(1.4.dp.toPx()))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Pages[page].first.uppercase(),
                    style = TextStyle(
                        color = Ink,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        shadow = Shadow(tone.a, Offset.Zero, 18f)
                    ),
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(if (muted) Glyph.SPEAKER else Glyph.NOTE, Ink, 14.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    percent(live.battery),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.border(1.5.dp, tone.a, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(live.time, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.weight(1f)) {
                Column(
                    Modifier.width(92.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(tone.tile).border(1.8.dp, tone.a, CircleShape)
                            .clickable { onPage(-1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(width = 15.dp, height = 2.5.dp).background(Color.White))
                    }
                    Pages.forEachIndexed { index, (name, icon) ->
                        val selected = page == index
                        Row(Modifier.fillMaxWidth().clickable { onPage(index) }, verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(width = 4.dp, height = 42.dp).background(if (selected) tone.a else Color.Transparent))
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) tone.a.copy(alpha = 0.3f) else Color.Transparent)
                                        .border(1.5.dp, if (selected) tone.a else Color.Transparent, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, if (selected) Ink else Faded, 21.dp)
                                }
                                Text(name, color = if (selected) Ink else Faded, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PageContent(page, tone, muted, locked, actions)
                }
            }
        }
    }
}

@Composable
private fun PageContent(page: Int, tone: Tone, muted: Boolean, locked: Boolean, actions: Actions) {
    when (page) {
        0 -> {
            val free = AllSettings.perfSpeedCap.state
            val max = AllSettings.perfMaxFpsMode.state
            Header("FPS", tone)
            Big("FPS livre (SpeedCap)*", tone, free, onClick = actions.free)
            Big("Modo FPS máximo*", tone, max, onClick = actions.max)
            Big("Registrar travadas", tone, AntiStutter.phase == AntiStutter.Phase.RECORDING, onClick = actions.record)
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
                    Triple("Temp.", temp, { AllSettings.statsTemp.save(!temp) }),
                    Triple("Todos", ram && battery && cpu && gpu && temp, actions.meter)
                ),
                tone
            )
        }
        1 -> {
            Header("CONTROLES", tone)
            Big("Editar botões, teclado e mouse", tone, true, onClick = actions.full)
            Text("Abre as opções de controle do Launcher: layout dos botões, mouse, gestos, teclado e sair do jogo.", color = Faded, fontSize = 10.sp)
            Header("TELA DE TOQUE", tone)
            Big("Travar giro da tela", tone, locked, onClick = actions.turn)
        }
        2 -> {
            Header("FORMATO", tone)
            Three(Crosses.mapIndexed { i, name -> Triple(name, PlagMenuPrefs.cross == i, { PlagMenuPrefs.saveCross(i) }) }, tone)
            Header("TAMANHO", tone)
            Three(CrossSizes.mapIndexed { i, name -> Triple(name, PlagMenuPrefs.crossSize == i, { PlagMenuPrefs.saveCrossSize(i) }) }, tone)
            Header("COR", tone)
            Three(CrossColors.mapIndexed { i, name -> Triple(name, PlagMenuPrefs.crossColor == i, { PlagMenuPrefs.saveCrossColor(i) }) }, tone)
        }
        3 -> {
            Header("IMAGEM", tone)
            Sliders(tone, Modifier.fillMaxWidth())
            Big("Travar na maior taxa (Hz)", tone, PlagMenuPrefs.lockHz, onClick = actions.lockHz)
            Big("Coolers: 60 Hz e menos brilho", tone, PlagMenuPrefs.cooling, onClick = actions.cool)
        }
        4 -> {
            Header("SOM DO JOGO", tone)
            Sliders(tone, Modifier.fillMaxWidth())
            Big("Silenciar o jogo", tone, muted, onClick = actions.mute)
        }
        else -> {
            Header("LAUNCHER", tone)
            Big("Abrir todas as configurações", tone, true, onClick = actions.full)
            Header("BOLINHA DO MENU", tone)
            Three(Balls.mapIndexed { i, name -> Triple(name, PlagMenuPrefs.ball == i, { PlagMenuPrefs.saveBall(i) }) }, tone)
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
