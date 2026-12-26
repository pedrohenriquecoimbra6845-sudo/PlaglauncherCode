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

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.legal.AvailableAgreement
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.PlagPhotoBackground
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import com.movtery.zalithlauncher.ui.components.rememberDrawClock
import com.movtery.zalithlauncher.ui.screens.game.elements.LoadedSkin
import com.movtery.zalithlauncher.ui.screens.game.elements.LoadingSkinWalker
import com.movtery.zalithlauncher.ui.screens.main.control_editor.InfoLayoutTextItem
import com.movtery.zalithlauncher.viewmodel.SplashBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.sin

/**
 * Plag Launcher: the welcome of the first install. Over the picture, with tubes at the corners: the Plag character in
 * the middle waving hello, the greeting at one side and the agreements with the start button at the other.
 */
@Composable
fun WelcomeScreen(
    onFinished: () -> Unit,
    availableAgreement: StateFlow<AvailableAgreement?>,
    screenViewModel: SplashBackStackViewModel,
    modifier: Modifier = Modifier
) {
    BaseScreen(
        screenKey = SplashOperation.Welcome,
        currentKey = screenViewModel.splashScreen.currentKey
    ) { isVisible ->
        val agreement by availableAgreement.collectAsStateWithLifecycle()
        var started by remember { mutableStateOf(false) }
        var agreementRequired by remember(agreement) { mutableStateOf(agreement != null) }
        var agreementChecked by remember(agreement) { mutableStateOf(false) }
        val onStart = {
            if (!agreementRequired || agreementChecked) {
                started = true
                onFinished()
            }
        }

        val enter by animateFloatAsState(if (isVisible) 1f else 0f, tween(700), label = "welcome")
        val clock = rememberDrawClock()
        val skin = remember { LoadedSkin(plagSkinBitmap().asImageBitmap(), 1, false, false) }

        val character: @Composable (Modifier) -> Unit = { place ->
            LoadingSkinWalker(
                skin = skin,
                clock = clock,
                modifier = place,
                turn = { sin(clock.longValue / 1400f) * 0.3f },
                stride = 0f,
                wave = true
            )
        }
        val panel: @Composable (Modifier, Boolean) -> Unit = { place, scrolls ->
            Surface(
                modifier = place,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WelcomeIntroduction(
                        availableAgreement = availableAgreement,
                        agreementChecked = agreementChecked,
                        onAgreementCheckedChange = { agreementChecked = it },
                        onAgreementRequiredChange = { agreementRequired = it },
                        modifier = if (scrolls) {
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxWidth()
                        }
                    )
                    ScalingActionButton(
                        modifier = Modifier
                            .align(Alignment.End)
                            .defaultMinSize(minHeight = 48.dp),
                        enabled = (!agreementRequired || agreementChecked) && !started,
                        onClick = onStart
                    ) {
                        Text(text = stringResource(R.string.welcome_screen_start))
                    }
                }
            }
        }

        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            PlagPhotoBackground(Modifier.fillMaxSize())
            Canvas(modifier = Modifier.fillMaxSize()) { drawCornerTubes(clock.longValue) }

            if (maxWidth >= 600.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp, vertical = 14.dp)
                        .graphicsLayer { alpha = enter },
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Greeting(Modifier.weight(0.8f))
                    character(
                        Modifier
                            .weight(0.75f)
                            .fillMaxHeight()
                    )
                    panel(
                        Modifier
                            .weight(1.25f)
                            .fillMaxHeight(),
                        true
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                        .graphicsLayer { alpha = enter },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Greeting(Modifier.fillMaxWidth())
                    character(
                        Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    )
                    panel(Modifier.fillMaxWidth(), false)
                }
            }
        }
    }
}

@Composable
private fun Greeting(modifier: Modifier = Modifier) {
    val shadow = Shadow(Color.Black, Offset(0f, 3f), 10f)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "BEM-VINDO!",
            style = TextStyle(
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                shadow = shadow
            ),
            maxLines = 1
        )
        Text(
            text = BuildKeys.LAUNCHER_NAME,
            style = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, shadow = shadow)
        )
        Text(
            text = stringResource(R.string.welcome_screen_subtitle),
            style = TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, shadow = shadow)
        )
    }
}

@Composable
private fun WelcomeIntroduction(
    availableAgreement: StateFlow<AvailableAgreement?>,
    agreementChecked: Boolean,
    onAgreementCheckedChange: (Boolean) -> Unit,
    onAgreementRequiredChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val agreement by availableAgreement.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var documents by remember(agreement) {
        mutableStateOf<List<AvailableAgreement.DocumentFile.Data>>(emptyList())
    }
    var selectedDocument by remember(agreement) {
        mutableStateOf<AvailableAgreement.DocumentFile.Data?>(null)
    }

    LaunchedEffect(agreement) {
        val region = if (Locale.getDefault().country.equals("CN", ignoreCase = true)) "zh" else "global"
        val selectedAgreement = agreement?.files?.firstOrNull {
            it.effectiveRegion.equals(region, ignoreCase = true)
        } ?: agreement?.files?.firstOrNull {
            it.effectiveRegion.equals("global", ignoreCase = true)
        }

        val availableDocuments = withContext(Dispatchers.IO) {
            selectedAgreement?.dataList.orEmpty().filter {
                it.title.isNotBlank() && it.path.isNotBlank() && runCatching {
                    context.assets.open(it.path).close()
                }.isSuccess
            }
        }
        documents = availableDocuments
        onAgreementRequiredChange(availableDocuments.isNotEmpty())
        if (availableDocuments.isEmpty()) onAgreementCheckedChange(false)
    }

    CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodySmall) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.welcome_screen_intro_primary, BuildKeys.LAUNCHER_NAME))
                Text(text = stringResource(R.string.welcome_screen_intro_core))
            }

            if (documents.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.welcome_screen_agreement_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                documents.forEach { document ->
                    InfoLayoutTextItem(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selectedDocument = document },
                        title = document.title,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = agreementChecked,
                        onCheckedChange = onAgreementCheckedChange
                    )
                    Text(
                        text = stringResource(R.string.welcome_screen_agreement_confirmation),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }

    selectedDocument?.let { document ->
        Box {
            AgreementDocumentDialog(
                document = document,
                onDismissRequest = { selectedDocument = null }
            )
        }
    }
}

/** The character of Plag: black hair, a black hoodie with the white P, white hands. Painted on a 64x64 skin. */
private fun plagSkinBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint()
    fun rect(x: Int, y: Int, w: Int, h: Int, color: Long) {
        paint.color = color.toInt()
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
    }
    val white = 0xFFF2F2F2L
    val black = 0xFF121212L
    val gray = 0xFF4A4A4AL
    //head
    rect(0, 8, 32, 8, white)
    rect(8, 0, 8, 8, black)
    rect(16, 0, 8, 8, white)
    rect(0, 8, 32, 2, black)
    rect(0, 10, 6, 2, black)
    rect(18, 10, 6, 2, black)
    rect(24, 8, 8, 8, black)
    rect(10, 12, 1, 2, black)
    rect(13, 12, 1, 2, black)
    rect(11, 14, 2, 1, gray)
    //hoodie with the P
    rect(16, 20, 24, 12, black)
    rect(20, 16, 16, 4, black)
    rect(22, 23, 1, 6, white)
    rect(23, 23, 2, 1, white)
    rect(25, 24, 1, 2, white)
    rect(23, 26, 2, 1, white)
    //arms and hands
    rect(40, 20, 16, 12, black)
    rect(44, 16, 8, 4, black)
    rect(40, 29, 16, 3, white)
    rect(32, 52, 16, 12, black)
    rect(36, 48, 8, 4, black)
    rect(32, 61, 16, 3, white)
    //legs and shoes
    rect(0, 20, 16, 12, gray)
    rect(4, 16, 8, 4, gray)
    rect(0, 30, 16, 2, white)
    rect(16, 52, 16, 12, gray)
    rect(20, 48, 8, 4, gray)
    rect(16, 62, 16, 2, white)
    return bitmap
}

/** Four tubes at the corners, with their turns, and black and white lava running inside */
private fun DrawScope.drawCornerTubes(ms: Long) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val thick = 20.dp.toPx()
    val tubes = listOf(
        //top left: comes from the side and goes up
        Path().apply {
            moveTo(-thick, h * 0.26f)
            lineTo(w * 0.04f, h * 0.26f)
            cubicTo(w * 0.08f, h * 0.26f, w * 0.08f, h * 0.26f, w * 0.08f, h * 0.17f)
            lineTo(w * 0.08f, -thick)
        },
        //top right: comes down, turns and goes back up
        Path().apply {
            moveTo(w * 0.86f, -thick)
            lineTo(w * 0.86f, h * 0.10f)
            cubicTo(w * 0.86f, h * 0.24f, w * 0.96f, h * 0.24f, w * 0.96f, h * 0.10f)
            lineTo(w * 0.96f, -thick)
        },
        //bottom left: from the bottom up, over and down again
        Path().apply {
            moveTo(w * 0.04f, h + thick)
            lineTo(w * 0.04f, h * 0.82f)
            cubicTo(w * 0.04f, h * 0.68f, w * 0.14f, h * 0.68f, w * 0.14f, h * 0.82f)
            lineTo(w * 0.14f, h + thick)
        },
        //bottom right: from the bottom up and to the side
        Path().apply {
            moveTo(w * 0.92f, h + thick)
            lineTo(w * 0.92f, h * 0.84f)
            cubicTo(w * 0.92f, h * 0.76f, w * 0.92f, h * 0.76f, w * 0.96f, h * 0.76f)
            lineTo(w + thick, h * 0.76f)
        }
    )
    val flow = (ms % 1_000_000L) / 14f
    for (tube in tubes) {
        drawPath(tube, Color.White.copy(alpha = 0.9f), style = Stroke(thick + 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(tube, Color(0xFF0E0E0E), style = Stroke(thick, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(
            tube,
            Color(0xFFBDBDBD),
            style = Stroke(
                thick * 0.5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(thick * 1.2f, thick * 1.1f), -flow)
            )
        )
        drawPath(
            tube,
            Color.White,
            style = Stroke(
                thick * 0.16f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(thick * 0.4f, thick * 1.9f), -flow * 1.4f)
            )
        )
    }
}
