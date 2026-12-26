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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.movtery.zalithlauncher.tokito.Brand
import com.movtery.zalithlauncher.tokito.PlagChangelog
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.movtery.zalithlauncher.BuildConfig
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
private const val VERSION = "version"

private const val TAU = 6.2831855f

/** The two looks of the animation: gold for the first entry and blue-green for an update */
private class WelcomePalette(val main: Color, val deep: Color)

private val GoldPalette = WelcomePalette(Color(0xFFFFE564), Color(0xFFE8B000))
private val UpdatePalette = WelcomePalette(Color(0xFF7DF0FF), Color(0xFF0099C2))

private enum class WelcomeKind { First, Update }

private val Instructions = listOf(
    "Toque em Jogar para abrir o Minecraft",
    "Baixe mods, modpacks, texturas e shaders pelo Launcher",
    "Use o botão Layout para trocar o visual",
    "Entre na sua conta para usar a sua skin"
)

/**
 * Plag Launcher: the welcome is not a screen of its own. It is an animation over the home screen, made like the reveal of a
 * mutation of the Roblox game Fisch (the video that the player sent): a flash of warm light, two curved streaks of light that
 * sweep the screen, white four-point stars that pop all over it, a big flare with a long horizontal streak behind the title, and
 * little sparks that float up while the text stays; then it fades. A sound made by the code plays with it.
 * - First entry (the first time ever): "Bem-vindo, {player}" in gold and under it how to use the launcher.
 * - After an update: "Launcher atualizado para {version}" in blue-green and under it what was added, resolved, removed
 *   and fixed.
 * It leaves by itself (with an account, or after an update) or on tap.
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
    val versionLabel = remember { Brand.versionLabel }
    val kind = remember {
        when {
            !prefs.getBoolean(SEEN, false) -> WelcomeKind.First
            prefs.getString(VERSION, null) != BuildConfig.VERSION_NAME -> WelcomeKind.Update
            else -> null
        }
    }
    var visible by remember {
        val show = !TokitoEntry.shownInProcess && kind != null
        TokitoEntry.shownInProcess = true
        mutableStateOf(show)
    }

    if (!visible || kind == null) {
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
        //signed in already (or an update): it leaves by itself, with time to read
        if (kind == WelcomeKind.Update) {
            delay(11000)
            leaving = true
        } else if (AccountsManager.currentAccountFlow.value != null) {
            delay(9500)
            leaving = true
        }
    }

    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        prefs.edit().putBoolean(SEEN, true).putString(VERSION, BuildConfig.VERSION_NAME).apply()
        fade.animateTo(0f, tween(durationMillis = 700))
        visible = false
        TokitoEntry.finished.value = true
    }

    BackHandler(enabled = !leaving) {
        leaving = true
    }

    val palette = if (kind == WelcomeKind.Update) UpdatePalette else GoldPalette
    //where the center of the flare and of the title is, as a part of the height of the screen
    val titleAt = if (kind == WelcomeKind.Update) 0.19f else 0.34f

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
                if (ready && (account != null || kind == WelcomeKind.Update)) leaving = true
            }
    ) {
        if (!started) return@BoxWithConstraints
        val height = maxHeight
        val clock = rememberDrawClock()
        PlagRevealSound()
        Canvas(modifier = Modifier.fillMaxSize()) { drawVideoWelcome(clock.longValue, palette, size.height * titleAt) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = height * titleAt - 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                modifier = Modifier.graphicsLayer {
                    val part = ((clock.longValue - PLAG_TITLE_LAND_MS) / 380f).coerceIn(0f, 1f)
                    val ease = 1f - (1f - part) * (1f - part)
                    alpha = part
                    scaleX = 1.45f - 0.45f * ease
                    scaleY = 1.45f - 0.45f * ease
                },
                text = if (kind == WelcomeKind.Update) {
                    "Launcher atualizado para $versionLabel"
                } else {
                    account?.let { "Bem-vindo, ${it.username}" } ?: "Bem-vindo"
                },
                style = TextStyle(
                    color = palette.main,
                    fontSize = if (kind == WelcomeKind.Update) 30.sp else 40.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    shadow = Shadow(palette.deep, Offset.Zero, 30f)
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (kind == WelcomeKind.Update) {
                val entry = remember { PlagChangelog.forVersion(BuildConfig.VERSION_NAME) }
                if (entry != null) {
                    UpdateSections(entry = entry, palette = palette, clock = clock)
                }
            } else {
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
        }

        if (ready) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            ) {
                if (kind == WelcomeKind.First && account == null) {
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

/** The cards of the update: what was added, resolved, removed and fixed (only the ones that have something), two by row */
@Composable
private fun UpdateSections(
    entry: PlagChangelog.Entry,
    palette: WelcomePalette,
    clock: MutableLongState
) {
    val sections = listOf(
        "Adicionado" to entry.added,
        "Resolvido" to entry.resolved,
        "Removido" to entry.removed,
        "Corrigido" to entry.fixed
    ).filter { it.second.isNotEmpty() }
    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        sections.chunked(2).forEachIndexed { row, items ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEachIndexed { column, (title, lines) ->
                    SectionCard(
                        title = title,
                        lines = lines,
                        palette = palette,
                        clock = clock,
                        appearAt = PLAG_TITLE_LAND_MS + 500L + (row * 2 + column) * 260L,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (items.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    lines: List<String>,
    palette: WelcomePalette,
    clock: MutableLongState,
    appearAt: Long,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .graphicsLayer {
                val part = ((clock.longValue - appearAt) / 420f).coerceIn(0f, 1f)
                alpha = part
                translationY = (1f - part) * 16.dp.toPx()
            }
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, palette.main.copy(alpha = 0.55f), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = TextStyle(
                color = palette.main,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                shadow = Shadow(palette.deep, Offset.Zero, 14f)
            )
        )
        lines.take(3).forEach { line ->
            Text(
                text = "• $line",
                style = TextStyle(color = Color.White.copy(alpha = 0.92f), fontSize = 11.5.sp, lineHeight = 14.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
 * The reveal, made like the video of the game Fisch. In order of time:
 *  1. a flash of warm light with a haze in the top left corner (the first second),
 *  2. two big curved streaks of white light that sweep the screen (the first second and a half),
 *  3. white stars of four points that pop and go away, all over the screen (the first two seconds),
 *  4. a flare behind the title: a long thin horizontal streak, a shorter vertical one, a halo, rays and a bright star that breathe,
 *  5. small sparks that float up and twinkle while the text stays.
 */
private fun DrawScope.drawVideoWelcome(ms: Long, palette: WelcomePalette, titleY: Float) {
    val w = size.width
    val h = size.height
    val md = size.minDimension
    if (md <= 0f) return
    val cx = w / 2f
    val center = Offset(cx, titleY)
    val t = ms / 1000f
    val main = palette.main
    val deep = palette.deep

    //1) the flash and the haze
    if (ms < 1100L) {
        val f = 1f - ms / 1100f
        val strong = f * f
        val radius = maxOf(w, h) * (0.55f + 0.5f * (1f - f))
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.55f * strong), main.copy(alpha = 0.42f * strong), Color.Transparent),
                center = center,
                radius = radius
            ),
            size = size
        )
        drawRect(
            brush = Brush.linearGradient(
                listOf(main.copy(alpha = 0.40f * f), Color.Transparent),
                start = Offset.Zero,
                end = Offset(w * 0.55f, h * 0.65f)
            ),
            size = size
        )
    }

    //2) two curved streaks of light: a bright head runs along the curve and a tail of light stays behind it
    if (ms < 1700L) {
        val run = (ms / 650f).coerceIn(0f, 1f)
        val head = 1f - (1f - run) * (1f - run)
        val tail = (head - 0.42f).coerceAtLeast(0f)
        val fade = (1f - (ms - 900L) / 800f).coerceIn(0f, 1f)
        val curves = listOf(
            Path().apply {
                moveTo(w * 0.86f, -h * 0.05f)
                cubicTo(w * 0.52f, h * 0.22f, w * 0.60f, h * 0.72f, w * 1.06f, h * 0.96f)
            },
            Path().apply {
                moveTo(-w * 0.05f, h * 0.92f)
                cubicTo(w * 0.36f, h * 0.70f, w * 0.40f, h * 0.26f, w * 0.14f, -h * 0.05f)
            }
        )
        val measure = PathMeasure()
        for ((index, curve) in curves.withIndex()) {
            measure.setPath(curve, false)
            val length = measure.length
            val a = tail * (1f - index * 0.12f)
            val b = (head * (1f - index * 0.12f)).coerceAtLeast(a + 0.001f)
            val piece = Path()
            if (measure.getSegment(a * length, b * length, piece, true)) {
                drawPath(piece, main.copy(alpha = 0.30f * fade), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
                drawPath(piece, Color.White.copy(alpha = 0.95f * fade), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }

    //3) the white stars that pop: each one is born, grows to its biggest size and goes away
    for (i in 0 until 24) {
        val born = 60L + (i * 61L) % 1500L
        val life = 650L + (i % 4) * 150L
        val age = ms - born
        if (age < 0L || age > life) continue
        val u = age / life.toFloat()
        val pop = sin(u * PI.toFloat())
        val x = w * (0.04f + 0.92f * ((i * 37) % 100) / 100f)
        val y = h * (0.05f + 0.90f * ((i * 53) % 100) / 100f)
        val radius = (9 + (i % 5) * 5).dp.toPx() * pop
        rotate(degrees = i * 17f + u * 40f, pivot = Offset(x, y)) {
            drawStar(x, y, radius, Color.White.copy(alpha = 0.55f + 0.45f * pop))
        }
        drawCircle(main.copy(alpha = 0.25f * pop), radius * 0.55f, Offset(x, y))
    }

    //4) the flare behind the title (it starts a little after the flash and then breathes)
    val since = (ms - 250L) / 1000f
    if (since >= 0f) {
        val grow = (since / 0.45f).coerceIn(0f, 1f)
        val breathe = 0.88f + 0.12f * sin(t * 1.7f)

        val halo = md * 0.24f
        scale(scaleX = 2.8f, scaleY = 0.62f, pivot = center) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(main.copy(alpha = 0.45f * grow), main.copy(alpha = 0.12f * grow), Color.Transparent),
                    center = center,
                    radius = halo
                ),
                radius = halo,
                center = center
            )
        }

        //the long thin horizontal streak (with a soft wide band around it)
        val half = w * 0.46f * grow * breathe
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, deep.copy(alpha = 0.30f * grow), Color.Transparent),
                startX = cx - half * 0.9f,
                endX = cx + half * 0.9f
            ),
            topLeft = Offset(cx - half * 0.9f, titleY - 10.dp.toPx()),
            size = Size(half * 1.8f, 20.dp.toPx())
        )
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, main.copy(alpha = 0.55f * grow), Color.White.copy(alpha = 0.95f * grow), main.copy(alpha = 0.55f * grow), Color.Transparent),
                startX = cx - half,
                endX = cx + half
            ),
            topLeft = Offset(cx - half, titleY - 1.2.dp.toPx()),
            size = Size(half * 2f, 2.4.dp.toPx())
        )
        //the vertical streak is shorter
        val tall = h * 0.30f * grow * breathe
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, main.copy(alpha = 0.45f * grow), Color.White.copy(alpha = 0.9f * grow), main.copy(alpha = 0.45f * grow), Color.Transparent),
                startY = titleY - tall,
                endY = titleY + tall
            ),
            topLeft = Offset(cx - 1.1.dp.toPx(), titleY - tall),
            size = Size(2.2.dp.toPx(), tall * 2f)
        )
        //the soft rays in between
        for (i in 0 until 8) {
            val angle = i * TAU / 8f + 0.42f + t * 0.05f
            val part = if (i % 4 == 0) 0.62f else if (i % 2 == 0) 0.42f else 0.26f
            val length = md * part * grow * breathe
            val end = Offset(cx + cos(angle) * length, titleY + sin(angle) * length)
            drawLine(
                brush = Brush.linearGradient(listOf(main.copy(alpha = 0.55f * grow), Color.Transparent), start = center, end = end),
                start = center,
                end = end,
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        //the bright star in the middle of the flare
        drawStar(cx, titleY, md * 0.10f * grow * breathe, Color.White.copy(alpha = 0.85f * grow))
    }

    //5) the sparks that float up and twinkle while the text stays
    val appear = ((ms - 400L) / 600f).coerceIn(0f, 1f)
    if (appear > 0f) {
        for (i in 0 until 22) {
            val speed = 0.020f + (i % 5) * 0.006f
            val phase = (t * speed + i * 0.137f) % 1f
            val x = w * ((i * 29) % 100) / 100f + sin(t * 0.8f + i) * 8.dp.toPx()
            val y = h * (1.05f - 1.10f * phase)
            val twinkle = (0.5f + 0.5f * sin(t * 3f + i * 1.7f)).coerceIn(0f, 1f)
            drawStar(x, y, (3 + (i % 3) * 2).dp.toPx() * twinkle, main.copy(alpha = 0.85f * twinkle * appear))
        }
    }
}
