/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.game.elements

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import com.movtery.zalithlauncher.ui.components.RainbowColors
import com.movtery.zalithlauncher.ui.components.gameFpsColor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.launch.FpsGovernorState
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.FpsDisplayMode
import com.movtery.zalithlauncher.tokito.PlagStats
import com.movtery.zalithlauncher.ui.components.FloatingBall
import com.movtery.zalithlauncher.ui.components.FpsColoredText
import com.movtery.zalithlauncher.ui.components.FpsRed
import com.movtery.zalithlauncher.ui.screens.game.PlagBallFace
import com.movtery.zalithlauncher.ui.screens.game.PlagMenuPrefs
import com.movtery.zalithlauncher.ui.theme.FpsLight
import com.movtery.zalithlauncher.ui.theme.NeonHexagon
import com.movtery.zalithlauncher.ui.theme.NeonLight
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import com.movtery.zalithlauncher.ui.theme.heatLightColor
import com.movtery.zalithlauncher.ui.theme.loadLightColor
import com.movtery.zalithlauncher.ui.theme.neonGlass
import com.movtery.zalithlauncher.ui.theme.rememberNeonLights
import com.movtery.zalithlauncher.ui.theme.reserveLightColor
import com.movtery.zalithlauncher.ui.theme.sparkleGlowStroke
import com.movtery.zalithlauncher.ui.theme.sparklePath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Plag Launcher: the two pieces that float over the game:
 *
 * - the menu ball with the FPS: a pixel block with a star in the middle that has the color of the level
 *   (10 FPS is red, then orange, yellow, green, cyan, and rainbow from 100 FPS), and the FPS beside it;
 * - the side panel: RAM, battery, CPU, GPU and temperature, each one with its own light. A tap changes its size.
 *
 * Each one can be dragged by itself, and the game menu has the switches for them.
 */

/** Room around a neon piece for its glow: the floating box clips what is outside of it, so the glow must fit inside */
private val GlowPad = 7.dp

/** How often the numbers of the side panel are read */
private const val STATS_INTERVAL_MS = 500L

/** The sizes that a tap on the side panel goes through */
private val StatsScales = listOf(0.8f, 1f, 1.3f, 1.6f)
private const val STATS_PREFS = "plag_stats_panel"
private const val STATS_SCALE_KEY = "scale"

@Composable
fun DraggableGameBall(
    position: Offset,
    onPositionChanged: (Offset) -> Unit,
    onSavePos: () -> Unit,
    opened: Boolean,
    alpha: Float = 1f,
    /** r0.2.5: size of the whole piece (1 = normal), the slider of the game menu */
    scale: Float = 1f,
    /** r0.2.5: the FPS is part of the same piece now, on its right side (no bubble of its own) */
    showFps: Boolean = false,
    gameFps: () -> Int = { 0 },
    fpsDisplayMode: FpsDisplayMode = FpsDisplayMode.NUMBER,
    fpsHistory: () -> List<Int> = { emptyList() },
    fpsMax: () -> Int = { 0 },
    fpsMin: () -> Int = { 0 },
    onClick: () -> Unit = {}
) {
    FloatingBall(
        modifier = Modifier.focusProperties {
            canFocus = false
        },
        position = position,
        onPositionChanged = onPositionChanged,
        onSavePos = onSavePos,
        onClick = onClick,
        alpha = alpha,
        color = Color.Transparent,
        shape = RectangleShape
    ) {
        PlagBallContent(
            opened = opened,
            scale = scale,
            showFps = showFps,
            fps = gameFps(),
            chart = fpsDisplayMode == FpsDisplayMode.CHART,
            fpsHistory = fpsHistory,
            fpsMax = fpsMax,
            fpsMin = fpsMin
        )
    }
}

/** The side panel: it starts on the left edge of the screen, under the top row */
@Composable
fun DraggableStatsPanel(
    position: Offset,
    onPositionChanged: (Offset) -> Unit,
    onSavePos: () -> Unit,
    alpha: Float = 1f
) {
    val showRam = AllSettings.statsRam.state
    val showBattery = AllSettings.statsBattery.state
    val showCpu = AllSettings.statsCpu.state
    val showGpu = AllSettings.statsGpu.state
    val showTemp = AllSettings.statsTemp.state
    if (showRam || showBattery || showCpu || showGpu || showTemp) {
        val density = LocalDensity.current
        val context = LocalContext.current
        val prefs = remember(context) { context.getSharedPreferences(STATS_PREFS, Context.MODE_PRIVATE) }
        var panelScale by remember { mutableFloatStateOf(prefs.getFloat(STATS_SCALE_KEY, 1f)) }
        val sample by rememberPlagStats()
        FloatingBall(
            modifier = Modifier.focusProperties {
                canFocus = false
            },
            position = position,
            onPositionChanged = onPositionChanged,
            onSavePos = onSavePos,
            onClick = {
                val next = StatsScales.firstOrNull { it > panelScale + 0.01f } ?: StatsScales.first()
                panelScale = next
                prefs.edit().putFloat(STATS_SCALE_KEY, next).apply()
            },
            alpha = alpha,
            color = Color.Transparent,
            shape = RectangleShape,
            defaultPosition = { _, _, _, _ ->
                Offset(with(density) { 4.dp.toPx() }, with(density) { 52.dp.toPx() })
            }
        ) {
            //the whole panel (texts, lights and spaces) grows or shrinks together
            CompositionLocalProvider(
                LocalDensity provides Density(density.density * panelScale, density.fontScale)
            ) {
                StatsPanelContent(
                    sample = sample,
                    showRam = showRam,
                    showBattery = showBattery,
                    showCpu = showCpu,
                    showGpu = showGpu,
                    showTemp = showTemp
                )
            }
        }
    }
}

/** Reads the numbers of the phone while the panel is on the screen (and only then) */
@Composable
private fun rememberPlagStats(): State<PlagStats.Sample?> {
    val context = LocalContext.current
    return produceState<PlagStats.Sample?>(initialValue = null) {
        val sampler = withContext(Dispatchers.IO) { PlagStats.Sampler(context) }
        value = withContext(Dispatchers.IO) { sampler.read() }
        while (isActive) {
            delay(STATS_INTERVAL_MS)
            value = withContext(Dispatchers.IO) { sampler.read() }
        }
    }
}

// -------------------------------------------------------------------------------------------- menu ball + FPS

/** Pixel grid of the ball (odd, so the star has a middle pixel) */
private const val BALL_GRID = 13

private val BallBorder = Color(0xFF111111)
private val BallBase = Color(0xFF8B8B8B)
private val BallLight = Color(0xFF9C9C9C)
private val BallDark = Color(0xFF7A7A7A)
private val BallEdgeLight = Color(0xFFD0D0D0)
private val BallEdgeDark = Color(0xFF555555)

/** The star of the middle, 7x7 pixels (a 4 point sparkle) */
private val StarPixels = listOf(
    "...#...",
    "...#...",
    "..###..",
    "#######",
    "..###..",
    "...#...",
    "...#..."
)

/**
 * The menu ball and the FPS in one piece. The ball is a pixel block in the style of the game's buttons (grey stone, dark
 * outline, light top edge, dark bottom edge; it looks pressed while the menu is open). The star in the middle has the color of
 * the FPS (red, orange, yellow, green, cyan, and a rainbow from 100 FPS). The FPS is written on its right, stuck to it.
 * The player can choose another look of the button in the game menu.
 */
@Composable
private fun PlagBallContent(
    opened: Boolean,
    scale: Float,
    showFps: Boolean,
    fps: Int,
    chart: Boolean,
    fpsHistory: () -> List<Int>,
    fpsMax: () -> Int,
    fpsMin: () -> Int
) {
    val s = scale.coerceIn(0.5f, 2f)
    val ball = (44f * s).dp
    Row(
        modifier = Modifier.padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (PlagMenuPrefs.ball == 0) {
            PixelBall(opened = opened, size = ball, fps = fps)
        } else {
            PlagBallFace(PlagMenuPrefs.ball, opened, ball, fps)
        }
        if (showFps && !opened) {
            if (chart) {
                FpsChart(
                    modifier = Modifier.padding(start = 2.dp),
                    history = fpsHistory(),
                    fpsMax = fpsMax(),
                    fpsMin = fpsMin()
                )
            } else {
                PixelFpsLabel(fps = fps, height = ball * 0.72f, scale = s)
            }
        }
    }
}

@Composable
private fun PixelBall(opened: Boolean, size: androidx.compose.ui.unit.Dp, fps: Int) {
    val starColor = if (fps > 0) gameFpsColor(fps) else Color(0xFFE0E0E0)
    //the rainbow (from 100 FPS) moves 8 times per second: the phase is only read while drawing
    var phase by remember { mutableIntStateOf(0) }
    if (starColor == null) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(125L)
                phase = (phase + 1) % RainbowColors.size
            }
        }
    }
    Canvas(modifier = Modifier.size(size)) {
        val cell = this.size.width / BALL_GRID
        fun pixel(x: Int, y: Int, color: Color) {
            drawRect(color = color, topLeft = Offset(x * cell, y * cell), size = Size(cell + 0.6f, cell + 0.6f))
        }
        val last = BALL_GRID - 1
        val topEdge = if (opened) BallEdgeDark else BallEdgeLight
        val bottomEdge = if (opened) BallEdgeLight else BallEdgeDark
        for (y in 0..last) {
            for (x in 0..last) {
                val corner = (x == 0 || x == last) && (y == 0 || y == last)
                if (corner) continue
                val color = when {
                    x == 0 || y == 0 || x == last || y == last -> BallBorder
                    y == 1 || x == 1 -> topEdge
                    y == last - 1 || x == last - 1 -> bottomEdge
                    else -> when ((x * 7 + y * 13 + x * y) % 5) {
                        0 -> BallLight
                        1 -> BallDark
                        else -> BallBase
                    }
                }
                pixel(x, y, color)
            }
        }
        //the star: a shadow one pixel down and right, then the star itself
        val origin = (BALL_GRID - StarPixels.size) / 2
        for (pass in 0..1) {
            for (row in StarPixels.indices) {
                for (col in StarPixels[row].indices) {
                    if (StarPixels[row][col] != '#') continue
                    val x = origin + col
                    val y = origin + row
                    if (pass == 0) {
                        pixel(x + 1, y + 1, Color.Black.copy(alpha = 0.45f))
                    } else {
                        val color = starColor ?: RainbowColors[(col + row + phase) % RainbowColors.size]
                        pixel(x, y, color)
                    }
                }
            }
        }
    }
}

/** The FPS beside the ball: dark pixel panel, number in white, "FPS" small */
@Composable
private fun PixelFpsLabel(fps: Int, height: androidx.compose.ui.unit.Dp, scale: Float) {
    Row(
        modifier = Modifier
            .height(height)
            .background(Color(0xCC1B1B1B))
            .border((2f * scale).dp, BallBorder)
            .padding(horizontal = (6f * scale).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((3f * scale).dp)
    ) {
        Text(
            modifier = Modifier.widthIn(min = (28f * scale).dp),
            text = if (fps > 0) fps.toString() else "—",
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = (16f * scale).sp,
                color = Color.White,
                shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), 3f)
            ),
            textAlign = TextAlign.End
        )
        Text(
            text = "FPS",
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = (9f * scale).sp,
                color = Color.White.copy(alpha = 0.6f)
            )
        )
        if (FpsGovernorState.danger) {
            //an old phone that is in danger gets a red warning sign
            Text(text = "⚠", fontSize = (11f * scale).sp, color = FpsRed)
        }
    }
}


// --------------------------------------------------------------------------------------------- side panel

@Composable
private fun StatsPanelContent(
    sample: PlagStats.Sample?,
    showRam: Boolean,
    showBattery: Boolean,
    showCpu: Boolean,
    showGpu: Boolean,
    showTemp: Boolean
) {
    val lights = rememberNeonLights()
    Box(modifier = Modifier.padding(GlowPad)) {
        Column(
            modifier = Modifier
                .neonGlass(shape = RoundedCornerShape(PlagCorners.of(14.dp)), lights = lights)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            if (showRam) {
                StatRow(
                    light = loadLightColor(sample?.ramPercent ?: PlagStats.UNKNOWN),
                    label = "RAM",
                    value = if (sample == null) DASH else "${gigabytes(sample.ramUsedMb)}/${gigabytes(sample.ramTotalMb)} GB"
                )
            }
            if (showBattery) {
                val percent = sample?.batteryPercent ?: PlagStats.UNKNOWN
                StatRow(
                    light = reserveLightColor(percent, sample?.charging == true),
                    label = "BAT",
                    value = if (percent < 0) DASH else "$percent%" + if (sample?.charging == true) " ⚡" else ""
                )
            }
            if (showCpu) {
                val percent = sample?.cpuPercent ?: PlagStats.UNKNOWN
                StatRow(
                    light = loadLightColor(percent),
                    label = "CPU",
                    value = if (percent < 0) DASH else "$percent%"
                )
            }
            if (showGpu) {
                val percent = sample?.gpuPercent ?: PlagStats.UNKNOWN
                val mhz = sample?.gpuMhz ?: PlagStats.UNKNOWN
                StatRow(
                    light = loadLightColor(percent),
                    label = "GPU",
                    value = when {
                        percent >= 0 -> "$percent%"
                        mhz >= 0 -> "$mhz MHz"
                        else -> DASH
                    }
                )
            }
            if (showTemp) {
                val celsius = sample?.tempC ?: Float.NaN
                val processor = sample?.tempIsProcessor == true
                StatRow(
                    light = heatLightColor(
                        celsius = celsius,
                        warm = if (processor) 60f else 38f,
                        hot = if (processor) 75f else 43f
                    ),
                    label = "TEMP",
                    //it says what was measured: the processor, or the battery when the processor cannot be read
                    value = if (celsius.isNaN()) DASH else "${celsius.roundToInt()}°C " + if (processor) "CPU" else "BAT"
                )
            }
        }
    }
}

private const val DASH = "—"

private fun gigabytes(megabytes: Int): String = String.format(Locale.getDefault(), "%.1f", megabytes / 1024f)

@Composable
private fun StatRow(
    light: Color,
    label: String,
    value: String
) {
    val shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1.5f), 4f)
    val base: TextStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp, shadow = shadow)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        NeonLight(color = light, diameter = 6.dp, glowPad = 3.dp)
        Text(
            modifier = Modifier.widthIn(min = 30.dp),
            text = label,
            style = base,
            color = Color.White.copy(alpha = 0.65f)
        )
        Text(
            modifier = Modifier.widthIn(min = 58.dp),
            text = value,
            style = base.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.End
        )
    }
}
