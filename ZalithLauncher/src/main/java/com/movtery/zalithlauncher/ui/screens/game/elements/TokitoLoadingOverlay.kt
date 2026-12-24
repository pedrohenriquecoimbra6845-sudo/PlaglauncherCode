/*
 * Tokito Launcher
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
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

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.tokito.TokitoBoot
import com.movtery.zalithlauncher.tokito.TokitoSystemInfo
import com.movtery.zalithlauncher.ui.components.FpsGreen
import com.movtery.zalithlauncher.ui.components.FpsRed
import com.movtery.zalithlauncher.ui.components.FpsYellow
import com.movtery.zalithlauncher.ui.components.VideoPlayer
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import com.movtery.zalithlauncher.utils.image.isImageFile
import com.movtery.zalithlauncher.utils.video.isVideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Plag Launcher: the waiting screen of the game. It covers the loading bar of Minecraft and shows
 *  - the background video or picture of the launcher (not the theme);
 *  - in the middle, the name of the launcher, the small 3D skin of the player (drag to turn it) over an animated
 *    portal, and the name of the player;
 *  - on the left the facts of the game, on the right the facts of the phone;
 *  - at the bottom the real progress.
 * It goes away by itself when the game says that it is ready, and the time that the game took is shown in a message.
 *
 * What moves is drawn from one clock that is only read while drawing, about 30 times a second, so the screen is not
 * composed again at every frame. The numbers of the phone are read every 1.5 seconds.
 */
@Composable
fun TokitoLoadingOverlay(
    versionName: String = "",
    game: TokitoSystemInfo.GameFacts? = null,
    player: TokitoSystemInfo.Player? = null
) {
    val context = LocalContext.current
    val loading = TokitoBoot.loading

    //the game said that it is ready: a short pause, then the loading screen goes away
    LaunchedEffect(TokitoBoot.ready) {
        if (TokitoBoot.ready) {
            delay(3500L)
            val seconds = TokitoBoot.elapsedSeconds()
            TokitoBoot.finish(context)
            Toast.makeText(
                context,
                context.getString(R.string.tokito_boot_done, seconds, TokitoBoot.TARGET_SECONDS),
                Toast.LENGTH_LONG
            ).show()
        }
    }
    //the game stopped writing in the log after its textures: it is at the title screen
    LaunchedEffect(loading) {
        while (loading) {
            delay(1000L)
            if (!TokitoBoot.ready && TokitoBoot.stage >= TokitoBoot.Stage.TEXTURES && TokitoBoot.quietMillis() > 12_000L) {
                TokitoBoot.markReadyByQuiet()
            }
        }
    }
    //the game never said it: do not keep the player waiting for ever
    LaunchedEffect(loading) {
        if (loading) {
            delay(TokitoBoot.MAX_LOADING_SECONDS * 1000L)
            TokitoBoot.finish(context)
        }
    }

    AnimatedVisibility(
        visible = loading,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(450))
    ) {
        LoadingContent(
            versionName = versionName,
            game = game,
            player = player,
            onSkip = { TokitoBoot.finish(context) }
        )
    }
}

/** A line of the information at the sides */
private class InfoRow(val label: String, val value: String, val color: Color? = null)

private val PortalBlue = Color(0xFF1E7BFF)
private val PortalDeep = Color(0xFF07168C)
private val Dim = Color(0xB3FFFFFF)

@Composable
private fun LoadingContent(
    versionName: String,
    game: TokitoSystemInfo.GameFacts?,
    player: TokitoSystemInfo.Player?,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    var elapsed by remember { mutableIntStateOf(TokitoBoot.elapsedSeconds()) }
    var logLine by remember { mutableStateOf("") }
    var javaText by remember { mutableStateOf("") }
    var timeOfDay by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf<TokitoSystemInfo.Phone?>(null) }
    var live by remember { mutableStateOf<TokitoSystemInfo.Live?>(null) }

    //what does not change is read once, out of the main thread
    LaunchedEffect(Unit) {
        phone = withContext(Dispatchers.IO) { runCatching { TokitoSystemInfo.phone(context) }.getOrNull() }
    }
    LaunchedEffect(Unit) {
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            elapsed = TokitoBoot.elapsedSeconds()
            logLine = TokitoBoot.lastLogLine()
            javaText = TokitoBoot.javaText()
            timeOfDay = format.format(Date())
            live = withContext(Dispatchers.IO) { runCatching { TokitoSystemInfo.live(context) }.getOrNull() }
            delay(1500L)
        }
    }
    //the clock of the drawings (about 30 frames a second)
    val clock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (nanos - last >= 33_000_000L) {
                    last = nanos
                    clock.longValue = nanos / 1_000_000L
                }
            }
        }
    }
    //the information at the sides slides in
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(durationMillis = 1100)) }

    val progress by animateFloatAsState(
        targetValue = TokitoBoot.progress,
        animationSpec = tween(durationMillis = 900),
        label = "boot-progress"
    )
    val lastSeconds = remember { TokitoBoot.lastSeconds(context) }
    val tip = stringResource(
        when ((elapsed / 6) % 6) {
            0 -> R.string.boot_tip_1
            1 -> R.string.boot_tip_2
            2 -> R.string.boot_tip_3
            3 -> R.string.boot_tip_4
            4 -> R.string.boot_tip_5
            else -> R.string.boot_tip_6
        }
    )
    //green while it is inside the goal, yellow after it
    val timeColor = if (elapsed <= TokitoBoot.TARGET_SECONDS) FpsGreen else FpsYellow

    val skin = rememberLoadingSkin(player?.skinPath, player?.slimHint)

    val phoneList = phoneRows(phone, live)
    val gameList = gameRows(game, javaText, player)
    val gameTitle = stringResource(R.string.boot_game_title)
    val phoneTitle = stringResource(R.string.boot_sys_title)

    Box(
        modifier = Modifier
            .fillMaxSize()
            //the loading screen does not let a tap through to the game only while it starts; after that it never holds
            //the touch (an unresponsive screen was one of the reported bugs)
            .then(
                if (elapsed < TokitoBoot.SKIP_AFTER_SECONDS) {
                    Modifier.pointerInput(Unit) { detectTapGestures { } }
                } else {
                    Modifier
                }
            )
    ) {
        LauncherBackgroundFill(Modifier.fillMaxSize())
        //darker at the bottom, so the white texts can be read over any picture
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.12f),
                        0.55f to Color.Black.copy(alpha = 0.20f),
                        1f to Color.Black.copy(alpha = 0.85f)
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                text = timeOfDay,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (versionName.isNotBlank()) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = versionName,
                    color = Dim,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                if (maxWidth >= 640.dp) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.weight(0.27f).fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            SidePanel(
                                gameTitle, gameList, fromLeft = true, enter = { enter.value },
                                modifier = Modifier.verticalScroll(rememberScrollState(), overscrollEffect = null)
                            )
                        }
                        PlayerStage(
                            modifier = Modifier.weight(0.46f).fillMaxHeight(),
                            skin = skin,
                            clock = clock,
                            playerName = player?.name
                        )
                        Box(
                            modifier = Modifier.weight(0.27f).fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            SidePanel(
                                phoneTitle, phoneList, fromLeft = false, enter = { enter.value },
                                modifier = Modifier.verticalScroll(rememberScrollState(), overscrollEffect = null)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState(), overscrollEffect = null),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlayerStage(
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                            skin = skin,
                            clock = clock,
                            playerName = player?.name
                        )
                        SidePanel(gameTitle, gameList, fromLeft = true, enter = { enter.value })
                        SidePanel(phoneTitle, phoneList, fromLeft = false, enter = { enter.value })
                    }
                }
            }
            BottomProgress(
                progress = progress,
                elapsed = elapsed,
                timeColor = timeColor,
                lastSeconds = lastSeconds,
                logLine = logLine,
                tip = tip
            )
        }

        if (elapsed >= TokitoBoot.SKIP_AFTER_SECONDS) {
            TextButton(
                shape = PlagCorners.buttonShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                onClick = onSkip
            ) {
                Text(text = stringResource(R.string.tokito_boot_skip), color = Color.White)
            }
        }
    }
}

/** What the background file of the launcher is */
private class Backdrop(val image: ImageBitmap?, val video: Boolean)

/** A big picture is read smaller, so it does not take the memory that the game needs */
private fun decodeScaled(file: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 2200) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
}

/** The background video (without sound) or picture that the player chose for the launcher */
@Composable
private fun LauncherBackgroundFill(modifier: Modifier) {
    val file = PathManager.FILE_LAUNCHER_BACKGROUND
    val backdrop by produceState<Backdrop?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (file.isImageFile()) Backdrop(decodeScaled(file), false)
                else if (file.isVideoFile()) Backdrop(null, true)
                else null
            }.getOrNull()
        }
    }
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF101A33), Color.Black)))) {
        val shown = backdrop
        if (shown?.video == true) {
            VideoPlayer(
                videoUri = Uri.fromFile(file),
                modifier = Modifier.fillMaxSize(),
                muted = true,
                loop = true
            )
        } else if (shown?.image != null) {
            Image(
                bitmap = shown.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** The name of the launcher behind, the portal, the small skin that can be turned and the name of the player */
@Composable
private fun PlayerStage(
    modifier: Modifier,
    skin: LoadedSkin,
    clock: MutableLongState,
    playerName: String?
) {
    val turn = remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, dragAmount ->
                change.consume()
                turn.floatValue += dragAmount * 0.012f
            }
        }
    ) {
        val titleSize = with(LocalDensity.current) { (maxWidth / 11f).toSp() }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = BuildKeys.LAUNCHER_NAME.uppercase(),
                color = Color.White,
                fontSize = titleSize,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "STUDIOS",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = titleSize * 0.36f,
                letterSpacing = titleSize * 0.3f,
                maxLines = 1,
                softWrap = false
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPortal(clock.longValue)
        }
        LoadingSkinWalker(
            skin = skin,
            clock = clock,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.5f)
                .fillMaxHeight(0.56f)
                .graphicsLayer {
                    //it floats over the portal
                    translationY = sin((clock.longValue % 600_000L) / 600f) * 4.dp.toPx()
                },
            turn = { turn.floatValue },
            stride = 0.18f
        )
        if (playerName != null) {
            Text(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = maxHeight * 0.79f),
                text = playerName,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The blue portal under the player: a glow, two columns of light, a turning ring and drops that go up */
private fun DrawScope.drawPortal(timeMs: Long) {
    val t = (timeMs % 600_000L) / 1000f
    val rx = minOf(size.width * 0.40f, size.height * 0.55f)
    if (rx <= 0f) return
    val ry = rx * 0.24f
    val center = Offset(size.width / 2f, size.height * 0.80f)
    val glow = rx * 1.15f * (1f + 0.03f * sin(t * 2.2f))

    //glow on the floor: a round gradient, flattened
    scale(scaleX = 1f, scaleY = ry / rx, pivot = center) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.Black.copy(alpha = 0.55f),
                0.62f to PortalDeep.copy(alpha = 0.55f),
                0.82f to PortalBlue.copy(alpha = 0.75f),
                1f to Color.Transparent,
                center = center,
                radius = glow
            ),
            radius = glow,
            center = center
        )
    }

    val columnHeight = size.height * 0.45f
    val columnWidth = rx * 0.16f
    val columnTop = center.y - columnHeight
    for (side in intArrayOf(-1, 1)) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, PortalBlue.copy(alpha = 0.38f)),
                startY = columnTop,
                endY = center.y
            ),
            topLeft = Offset(center.x + side * rx * 0.92f - columnWidth / 2f, columnTop),
            size = Size(columnWidth, columnHeight)
        )
    }

    val tiles = 18
    for (i in 0 until tiles) {
        val angle = i / tiles.toFloat() * 2f * PI.toFloat() + t * 0.55f
        val depth = (sin(angle) + 1f) / 2f
        val width = rx * (0.14f + 0.07f * depth)
        val height = width * 0.34f
        val topLeft = Offset(
            center.x + cos(angle) * rx * 0.86f - width / 2f,
            center.y + sin(angle) * ry * 0.86f - height / 2f
        )
        drawOval(PortalDeep.copy(alpha = 0.55f + 0.4f * depth), topLeft, Size(width, height))
        drawOval(PortalBlue.copy(alpha = 0.5f), topLeft, Size(width, height), style = Stroke(1.5.dp.toPx()))
    }

    for (i in 0 until 7) {
        val rise = (t * 0.16f + i * 0.143f) % 1f
        val x = center.x + cos(i * 2.4f) * rx * 0.8f
        val y = center.y + sin(i * 2.4f) * ry - rise * size.height * 0.5f
        val radius = rx * 0.022f
        val color = PortalDeep.copy(alpha = 1f - rise)
        drawCircle(color, radius, Offset(x, y))
        drawCircle(color, radius * 0.55f, Offset(x, y + radius))
    }
}

/** Each line slides in from its side, one after the other (only the layer moves, nothing is composed again) */
private fun Modifier.appear(index: Int, fromLeft: Boolean, enter: () -> Float): Modifier = graphicsLayer {
    val part = (enter() * 1.9f - index * 0.08f).coerceIn(0f, 1f)
    alpha = part
    translationX = (1f - part) * 56.dp.toPx() * (if (fromLeft) -1f else 1f)
}

/** The facts of one side of the screen */
@Composable
private fun SidePanel(
    title: String,
    rows: List<InfoRow>,
    fromLeft: Boolean,
    enter: () -> Float,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(PlagCorners.of(10.dp))
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            modifier = Modifier.appear(0, fromLeft, enter),
            text = title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        rows.forEachIndexed { index, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .appear(index + 1, fromLeft, enter)
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.46f))
                    .border(1.dp, PortalBlue.copy(alpha = 0.45f), shape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(0.4f),
                    text = row.label,
                    color = Dim,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    modifier = Modifier.weight(0.6f),
                    text = row.value,
                    color = row.color ?: Color.White,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** The real progress: the step of now, the bar, the time, the last line of the log and a tip */
@Composable
private fun BottomProgress(
    progress: Float,
    elapsed: Int,
    timeColor: Color,
    lastSeconds: Int,
    logLine: String,
    tip: String
) {
    val labels = listOf(
        R.string.tokito_boot_stage_start,
        R.string.tokito_boot_stage_java,
        R.string.tokito_boot_stage_resources,
        R.string.tokito_boot_stage_textures,
        R.string.tokito_boot_stage_sound
    )
    val current = TokitoBoot.stage.ordinal.coerceIn(0, labels.lastIndex)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(labels[current]),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.boot_percent, (progress * 100).toInt().coerceIn(0, 100)),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
        ) {
            val radius = CornerRadius(size.height / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = radius)
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(PortalDeep, PortalBlue)),
                size = Size(size.width * progress.coerceIn(0f, 1f), size.height),
                cornerRadius = radius
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.tokito_boot_time, elapsed, TokitoBoot.TARGET_SECONDS),
                color = timeColor,
                fontSize = 11.sp
            )
            if (lastSeconds > 0) {
                Text(
                    text = stringResource(R.string.boot_last_time, lastSeconds),
                    color = Dim,
                    fontSize = 11.sp
                )
            }
            Text(
                modifier = Modifier.weight(1f),
                text = logLine,
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(text = tip, color = Dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What is not known yet (the phone is still being read) */
private const val PENDING = "…"

/** The lines of the phone. The colors warn: little free RAM and a hot battery. */
@Composable
private fun phoneRows(phone: TokitoSystemInfo.Phone?, live: TokitoSystemInfo.Live?): List<InfoRow> {
    val rows = mutableListOf<InfoRow>()
    rows += InfoRow(stringResource(R.string.boot_row_model), phone?.model ?: PENDING)
    rows += InfoRow(stringResource(R.string.boot_row_android), phone?.android ?: PENDING)
    rows += InfoRow(stringResource(R.string.boot_row_cpu), phone?.cpu ?: PENDING)
    rows += InfoRow(stringResource(R.string.boot_row_gpu), phone?.gpu ?: PENDING)
    rows += InfoRow(stringResource(R.string.boot_row_driver), phone?.gpuDriver ?: PENDING)

    val ramFree = live?.ramFree ?: 0L
    val ramColor = when {
        ramFree <= 0L -> null
        ramFree < 1_073_741_824L -> FpsRed
        ramFree < 2_147_483_648L -> FpsYellow
        else -> null
    }
    rows += InfoRow(
        stringResource(R.string.boot_row_ram),
        if (phone != null && live != null) {
            stringResource(
                R.string.boot_value_free,
                TokitoSystemInfo.bytes(live.ramFree),
                TokitoSystemInfo.bytes(phone.ramTotal)
            )
        } else {
            PENDING
        },
        ramColor
    )
    rows += InfoRow(
        stringResource(R.string.boot_row_storage),
        if (phone != null) {
            stringResource(
                R.string.boot_value_free,
                TokitoSystemInfo.bytes(phone.storageFree),
                TokitoSystemInfo.bytes(phone.storageTotal)
            )
        } else {
            PENDING
        }
    )

    //the screen and its refresh rate (the rate that is on now, and the highest one that the screen has)
    val hz = (live?.hz ?: 0).takeIf { it > 0 } ?: (phone?.maxHz ?: 0)
    rows += InfoRow(
        stringResource(R.string.boot_row_screen),
        when {
            phone == null || phone.width <= 0 -> if (hz > 0) "$hz Hz" else PENDING
            phone.maxHz > hz && hz > 0 -> stringResource(R.string.boot_value_screen_max, phone.width, phone.height, hz, phone.maxHz)
            else -> stringResource(R.string.boot_value_screen, phone.width, phone.height, hz)
        }
    )

    if (live != null && live.batteryPercent >= 0) {
        val charging = stringResource(R.string.boot_charging)
        val parts = mutableListOf("${live.batteryPercent}%")
        if (live.batteryTemp > 0f) parts += "${Math.round(live.batteryTemp)} °C"
        if (live.charging) parts += charging
        val heat = when {
            live.batteryTemp >= 45f -> FpsRed
            live.batteryTemp >= 40f -> FpsYellow
            else -> null
        }
        rows += InfoRow(stringResource(R.string.boot_row_battery), parts.joinToString(" · "), heat)
    }
    rows += InfoRow(stringResource(R.string.boot_row_root), phone?.root ?: PENDING)
    return rows
}

/** The lines of the game */
@Composable
private fun gameRows(
    game: TokitoSystemInfo.GameFacts?,
    javaText: String,
    player: TokitoSystemInfo.Player?
): List<InfoRow> {
    val rows = mutableListOf<InfoRow>()
    if (game != null && game.minecraft.isNotBlank()) {
        rows += InfoRow(stringResource(R.string.boot_row_minecraft), game.minecraft)
    }
    rows += InfoRow(stringResource(R.string.boot_row_java), javaText.ifBlank { PENDING })
    if (game != null) {
        rows += InfoRow(stringResource(R.string.boot_row_renderer), game.renderer.ifBlank { "—" })
        rows += InfoRow(stringResource(R.string.boot_row_vkdriver), game.vulkanDriver.ifBlank { "—" })
        if (game.ramMb > 0) {
            rows += InfoRow(stringResource(R.string.boot_row_gamemem), stringResource(R.string.boot_value_mb, game.ramMb))
        }
        rows += InfoRow(stringResource(R.string.boot_row_mods), game.mods.toString())
    }
    if (player != null) {
        rows += InfoRow(stringResource(R.string.boot_row_account), stringResource(player.kindRes))
    }
    return rows
}
