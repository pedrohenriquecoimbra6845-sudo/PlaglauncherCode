/*
 * Tokito Launcher - unofficial modified version of Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 * Modifications Copyright (C) 2026 Tokito Launcher contributors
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

package com.movtery.zalithlauncher.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * State shared between the entry animation and the rest of the launcher.
 */
object TokitoEntry {
    /** true once the entry was handled during this app process (so it is not repeated on a recreate) */
    @Volatile
    var shownInProcess = false

    /** true once the entry animation is gone (or will not be shown at all); the first-run guide waits for it */
    val finished = MutableStateFlow(false)

    /**
     * true once the opening video is over (or will not be shown at all); the entry animation waits for it.
     * See [PlagIntroOverlay].
     */
    val introFinished = MutableStateFlow(false)
}

private const val PREFS = "plag_welcome"
private const val SEEN = "seen"

private val Gold = Color(0xFFFFE564)
private const val TAU = 6.2831855f

/** Where the title is, as a part of the height of the screen */
private const val TITLE_AT = 0.34f

private val Instructions = listOf(
    "Toque em Jogar para abrir o Minecraft",
    "Baixe mods, modpacks, texturas e shaders pelo Launcher",
    "Use o botão Layout para trocar o visual",
    "Entre na sua conta para usar a sua skin"
)

/**
 * Plag Launcher: the welcome is not a screen of its own. It is an animation over the home screen, only on the first
 * entry: a beam of light, "Bem-vindo" and the name of the player in gold with rays and stars, and under it how to use
 * the launcher. It leaves by itself (with an account) or on tap.
 *
 * @param onLoginMicrosoft opens the account screen on the Microsoft login
 * @param onLoginOther opens the account screen on the other login methods
 */
@Composable
fun TokitoEntryOverlay(
    onLoginMicrosoft: () -> Unit,
    onLoginOther: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var visible by remember {
        val show = !TokitoEntry.shownInProcess && !prefs.getBoolean(SEEN, false)
        TokitoEntry.shownInProcess = true
        mutableStateOf(show)
    }

    if (!visible) {
        LaunchedEffect(Unit) {
            TokitoEntry.finished.value = true
        }
        return
    }

    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()

    val fade = remember { Animatable(1f) }
    var started by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        //the opening video goes first
        withTimeoutOrNull(26000) { TokitoEntry.introFinished.first { it } }
        started = true
        delay(1500)
        ready = true
        //signed in already: it leaves by itself, with time to read
        if (AccountsManager.currentAccountFlow.value != null) {
            delay(9500)
            leaving = true
        }
    }

    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        prefs.edit().putBoolean(SEEN, true).apply()
        fade.animateTo(0f, tween(durationMillis = 700))
        visible = false
        TokitoEntry.finished.value = true
    }

    BackHandler(enabled = !leaving) {
        leaving = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            //only a veil: the home screen stays behind the animation
            .background(Color.Black.copy(alpha = if (started) 0.66f else 0f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (ready && account != null) leaving = true
            }
    ) {
        if (!started) return@BoxWithConstraints
        val height = maxHeight
        val clock = rememberDrawClock()
        PlagRevealSound()
        Canvas(modifier = Modifier.fillMaxSize()) { drawGoldenWelcome(clock.longValue) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = height * TITLE_AT - 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                modifier = Modifier.graphicsLayer {
                    val part = ((clock.longValue - PLAG_TITLE_LAND_MS) / 320f).coerceIn(0f, 1f)
                    val ease = 1f - (1f - part) * (1f - part)
                    alpha = part
                    scaleX = 1.8f - 0.8f * ease
                    scaleY = 1.8f - 0.8f * ease
                },
                text = account?.let { "Bem-vindo, ${it.username}" } ?: "Bem-vindo",
                style = TextStyle(
                    color = Gold,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    shadow = Shadow(Color(0xFFE8B000), Offset.Zero, 30f)
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Instructions.forEachIndexed { index, line ->
                Text(
                    modifier = Modifier.graphicsLayer {
                        val part = ((clock.longValue - PLAG_TITLE_LAND_MS - 500L - index * 260L) / 400f).coerceIn(0f, 1f)
                        alpha = part
                        translationY = (1f - part) * 14.dp.toPx()
                    },
                    text = line,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        shadow = Shadow(Color.Black, Offset(0f, 2f), 8f)
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (ready) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            ) {
                if (account == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            shape = PlagCorners.buttonShape,
                            onClick = {
                                onLoginMicrosoft()
                                leaving = true
                            }
                        ) {
                            Text(text = stringResource(R.string.tokito_entry_microsoft))
                        }
                        OutlinedButton(
                            shape = PlagCorners.buttonShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            onClick = {
                                onLoginOther()
                                leaving = true
                            }
                        ) {
                            Text(text = stringResource(R.string.tokito_entry_other))
                        }
                        TextButton(
                            shape = PlagCorners.buttonShape,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            onClick = { leaving = true }
                        ) {
                            Text(text = stringResource(R.string.tokito_entry_skip))
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.tokito_entry_tap),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

/** A sharp star of four points */
private fun DrawScope.drawStar(x: Float, y: Float, radius: Float, color: Color) {
    if (radius <= 0f) return
    val waist = radius * 0.13f
    val path = Path().apply {
        moveTo(x, y - radius)
        lineTo(x + waist, y - waist)
        lineTo(x + radius, y)
        lineTo(x + waist, y + waist)
        lineTo(x, y + radius)
        lineTo(x - waist, y + waist)
        lineTo(x - radius, y)
        lineTo(x - waist, y - waist)
        close()
    }
    drawPath(path, color)
}

/**
 * The golden reveal: a diagonal beam at the start, a halo and long thin rays behind the title, big white stars that
 * burst and go away, small golden twinkles that stay, and glowing marks on the floor.
 */
private fun DrawScope.drawGoldenWelcome(ms: Long) {
    val md = size.minDimension
    if (md <= 0f) return
    val cx = size.width / 2f
    val titleY = size.height * TITLE_AT
    val center = Offset(cx, titleY)
    val t = ms / 1000f
    val since = (ms - PLAG_TITLE_LAND_MS) / 1000f

    val beam = (1f - ms / 1300f).coerceIn(0f, 1f)
    if (beam > 0f) {
        val x = cx + (ms / 1300f - 0.4f) * size.width * 0.6f
        val half = md * 0.2f
        rotate(degrees = 38f, pivot = center) {
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Gold.copy(alpha = 0.4f * beam), Color.White.copy(alpha = 0.8f * beam), Gold.copy(alpha = 0.4f * beam), Color.Transparent),
                    startX = x - half,
                    endX = x + half
                ),
                topLeft = Offset(x - half, -size.width),
                size = Size(half * 2f, size.width * 3f)
            )
        }
    }

    if (since >= 0f) {
        val grow = (since / 0.35f).coerceIn(0f, 1f)
        val halo = md * 0.22f
        scale(scaleX = 2.6f, scaleY = 0.65f, pivot = center) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Gold.copy(alpha = 0.42f * grow), Gold.copy(alpha = 0.12f * grow), Color.Transparent),
                    center = center,
                    radius = halo
                ),
                radius = halo,
                center = center
            )
        }

        val breathe = 0.9f + 0.1f * sin(t * 2.2f)
        for (i in 0 until 8) {
            val angle = i * TAU / 8f + 0.42f + t * 0.05f
            val part = if (i % 4 == 0) 0.72f else if (i % 2 == 0) 0.48f else 0.28f
            val length = md * part * grow * breathe
            val end = Offset(cx + cos(angle) * length, titleY + sin(angle) * length)
            drawLine(
                brush = Brush.linearGradient(listOf(Gold.copy(alpha = 0.6f * grow), Color.Transparent), start = center, end = end),
                start = center,
                end = end,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val life = (1f - since / 3.6f).coerceIn(0f, 1f)
        if (life > 0f) {
            val rest = 1f - (since / 0.6f).coerceIn(0f, 1f)
            val out = 1f - rest * rest
            for (i in 0 until 18) {
                val angle = i * 2.399963f
                val reach = md * (0.22f + (i * 37 % 50) / 100f)
                val x = cx + cos(angle) * reach * out * 1.7f
                val y = titleY + sin(angle) * reach * out * 0.8f + since * md * 0.025f * (i % 3 - 1)
                val radius = md * (0.016f + (i % 4) * 0.015f) * (0.75f + 0.25f * sin(t * 6f + i))
                rotate(degrees = i * 23f + since * 18f, pivot = Offset(x, y)) {
                    drawStar(x, y, radius, Color.White.copy(alpha = life))
                }
            }
        }

        for (i in 0 until 14) {
            val x = cx + ((i * 61 % 100) / 100f - 0.5f) * size.width * 0.75f
            val y = titleY + ((i * 43 % 100) / 100f - 0.4f) * md * 0.8f
            val twinkle = sin(t * 3f + i * 1.9f).coerceAtLeast(0f)
            drawStar(x, y, 7.dp.toPx() * twinkle, Gold.copy(alpha = 0.85f * twinkle))
        }
    }

    //the marks on the floor, that fade after the burst
    val marks = (ms / 600f).coerceIn(0f, 1f) * (1f - (ms - 4600L) / 1200f).coerceIn(0f, 1f)
    if (marks > 0f) {
        val rx = md * 0.62f
        val ry = rx * 0.14f
        val floorY = size.height * 0.84f
        for (i in 0 until 22) {
            val angle = i * TAU / 22f + t * 0.3f
            val x = cx + cos(angle) * rx
            val y = floorY + sin(angle) * ry
            val w = md * 0.018f
            val h = w * 0.55f
            val glow = marks * (0.65f + 0.35f * sin(t * 4f + i))
            //each mark is made of three strokes, turned in a different way
            val points = listOf(
                Offset(x - w, y + h * (i % 3 - 1)),
                Offset(x - w * 0.2f, y - h),
                Offset(x + w * 0.3f, y + h * 0.6f * (i % 2)),
                Offset(x + w, y - h * (i % 3 - 1))
            )
            for (s in 0 until 3) {
                drawLine(Gold.copy(alpha = 0.35f * glow), points[s], points[s + 1], 7.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White.copy(alpha = glow), points[s], points[s + 1], 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
