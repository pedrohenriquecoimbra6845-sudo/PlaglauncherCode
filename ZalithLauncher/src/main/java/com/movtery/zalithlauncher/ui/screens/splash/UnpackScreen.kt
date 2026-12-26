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

package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.components.InstallableItem
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.PlagPhotoBackground
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import com.movtery.zalithlauncher.ui.components.rememberDrawClock
import com.movtery.zalithlauncher.viewmodel.SplashBackStackViewModel
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plag Launcher: the download of Java and of the other parts of the launcher. Over the same picture of the welcome,
 * one black and white lava tube for each part, in a row that is dragged sideways.
 */
@Composable
fun UnpackScreen(
    items: List<InstallableItem>,
    screenViewModel: SplashBackStackViewModel,
    onAgreeClick: () -> Unit = {}
) {
    BaseScreen(
        screenKey = SplashOperation.Unpacking,
        currentKey = screenViewModel.splashScreen.currentKey
    ) { _ ->
        val states = items.map { item -> item.state.collectAsStateWithLifecycle().value }
        val installing = states.any { it == InstallableItem.State.RUNNING }
        val hasFailed = states.any { it == InstallableItem.State.FAILED }
        val done = states.count { it == InstallableItem.State.FINISHED }
        val clock = rememberDrawClock()

        Box(modifier = Modifier.fillMaxSize()) {
            PlagPhotoBackground(Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Preparando o Launcher  •  $done de ${items.size}",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                LazyRow(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
                ) {
                    items(items) { item ->
                        LavaTube(
                            item = item,
                            clock = clock,
                            modifier = Modifier
                                .width(96.dp)
                                .fillMaxHeight()
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(
                            if (installing) R.string.splash_screen_installing else R.string.splash_screen_unpack_desc
                        ),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    ScalingActionButton(
                        enabled = !installing && states.any {
                            it == InstallableItem.State.NOT_STARTED ||
                                it == InstallableItem.State.PENDING ||
                                it == InstallableItem.State.FAILED
                        },
                        modifier = Modifier.width(200.dp),
                        onClick = onAgreeClick
                    ) {
                        MarqueeText(
                            text = stringResource(
                                if (hasFailed) R.string.generic_retry else R.string.splash_screen_agree
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LavaTube(
    item: InstallableItem,
    clock: MutableLongState,
    modifier: Modifier = Modifier
) {
    val state by item.state.collectAsStateWithLifecycle()
    val message by item.task.taskMessage.collectAsStateWithLifecycle()

    //the parts that know how far they are (they tell the percentage) fill the tube by the real progress; the others go up slowly
    //while they are being unpacked, and the tube fills up when they end
    val progress by item.task.progress.collectAsStateWithLifecycle()
    val level = remember { Animatable(0f) }
    LaunchedEffect(progress, state) {
        if (state == InstallableItem.State.RUNNING && progress >= 0f) {
            level.animateTo(progress.coerceIn(0.03f, 0.97f), tween(350))
        }
    }
    LaunchedEffect(state) {
        when (state) {
            InstallableItem.State.FINISHED -> level.animateTo(1f, tween(700))
            InstallableItem.State.RUNNING -> if (item.task.progress.value < 0f) {
                level.animateTo(0.92f, tween(45_000, easing = LinearOutSlowInEasing))
            }
            InstallableItem.State.PENDING -> level.animateTo(0.08f, tween(300))
            InstallableItem.State.FAILED -> Unit
            else -> level.snapTo(0f)
        }
    }
    val failed = state == InstallableItem.State.FAILED
    val phase = (item.name.hashCode() % 7).toFloat()

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .width(58.dp)
        ) {
            drawLavaTube(level.value, clock.longValue, phase, failed)
        }
        Text(
            text = item.name,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when (state) {
                InstallableItem.State.FINISHED -> "Pronto ✓"
                InstallableItem.State.RUNNING -> message ?: "Enchendo…"
                InstallableItem.State.FAILED -> "Falhou"
                InstallableItem.State.PENDING -> "Na fila"
                else -> "Aguardando"
            },
            color = if (failed) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.7f),
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A glass tube with black and white lava: the surface waves, bubbles go up and dark crusts float */
private fun DrawScope.drawLavaTube(level: Float, ms: Long, phase: Float, failed: Boolean) {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return
    val corner = CornerRadius(width / 2f)
    drawRoundRect(Color.Black.copy(alpha = 0.72f), cornerRadius = corner)

    val glass = Path().apply { addRoundRect(RoundRect(0f, 0f, width, height, corner)) }
    clipPath(glass) {
        if (level > 0f) {
            val top = height * (1f - level)
            val lava = Path().apply {
                moveTo(0f, top)
                var x = 0f
                while (x <= width + 4f) {
                    val wave = sin(x / width * 2f * PI.toFloat() + ms / 260f + phase) * 3.dp.toPx()
                    lineTo(x, top + wave)
                    x += 4f
                }
                lineTo(width, height)
                lineTo(0f, height)
                close()
            }
            drawPath(
                lava,
                Brush.verticalGradient(
                    listOf(Color.White, Color(0xFFC9C9C9), Color(0xFF787878), Color(0xFF2A2A2A)),
                    startY = top,
                    endY = height + 1f
                )
            )
            val depth = height - top
            //dark crusts that float slowly
            for (i in 0 until 4) {
                val y = top + depth * (0.2f + 0.2f * i) + sin(ms / 900f + i + phase) * 4.dp.toPx()
                val x = width * (0.18f + (i * 41 % 64) / 100f)
                drawOval(
                    Color.Black.copy(alpha = 0.28f),
                    Offset(x - width * 0.16f, y),
                    Size(width * 0.32f, width * 0.11f)
                )
            }
            //bubbles
            for (i in 0 until 7) {
                val rise = (ms / (1400f + i * 190f) + i * 0.17f + phase * 0.1f) % 1f
                val y = height - rise * depth
                val x = width * (0.2f + (i * 29 % 60) / 100f)
                drawCircle(Color.White.copy(alpha = 0.85f - 0.6f * rise), (2 + i % 3).dp.toPx(), Offset(x, y))
            }
        }
    }

    drawRoundRect(
        color = if (failed) Color(0xFFFF5252) else Color.White.copy(alpha = 0.85f),
        cornerRadius = corner,
        style = Stroke(2.dp.toPx())
    )
    //the light on the glass
    drawRoundRect(
        color = Color.White.copy(alpha = 0.18f),
        topLeft = Offset(width * 0.16f, height * 0.06f),
        size = Size(width * 0.11f, height * 0.88f),
        cornerRadius = CornerRadius(width * 0.06f)
    )
}
