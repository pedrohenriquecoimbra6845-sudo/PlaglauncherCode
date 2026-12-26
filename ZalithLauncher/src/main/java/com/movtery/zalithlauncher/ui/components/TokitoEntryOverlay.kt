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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.tokito.Brand
import com.movtery.zalithlauncher.tokito.TokitoSystemInfo
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.sin

/**
 * State shared between the entry screen and the rest of the launcher.
 */
object TokitoEntry {
    /** true once the entry screen was shown during this app process (so it is not repeated on a recreate) */
    @Volatile
    var shownInProcess = false

    /** true once the entry screen is gone (or will not be shown at all); the first-run guide waits for it */
    val finished = MutableStateFlow(false)

    /**
     * true once the opening video is over (or will not be shown at all); the entry screen waits for it.
     * See [PlagIntroOverlay].
     */
    val introFinished = MutableStateFlow(false)
}

/**
 * Plag Launcher: the welcome. Over the picture: the reveal effect with its sound, "Bem-vindo" and the name of the
 * player on top, the skin of the player in the middle and a few facts at the sides.
 * - With an account the launcher opens by itself after about five seconds (or on tap).
 * - Without an account: buttons to sign in with Microsoft, to use other ways, or to enter without an account.
 *
 * @param onLoginMicrosoft opens the account screen on the Microsoft login
 * @param onLoginOther opens the account screen on the other login methods
 */
@Composable
fun TokitoEntryOverlay(
    onLoginMicrosoft: () -> Unit,
    onLoginOther: () -> Unit
) {
    var visible by remember {
        val show = !TokitoEntry.shownInProcess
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
        //the opening video goes first (it never holds the entry screen for more than a few seconds)
        withTimeoutOrNull(26000) { TokitoEntry.introFinished.first { it } }
        started = true
        delay(1300)
        ready = true
        //signed in already: the welcome plays and the launcher opens by itself
        if (AccountsManager.currentAccountFlow.value != null) {
            delay(4600)
            leaving = true
        }
    }

    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        fade.animateTo(0f, tween(durationMillis = 260))
        visible = false
        TokitoEntry.finished.value = true
    }

    BackHandler(enabled = !leaving) {
        leaving = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                //tap to skip, only when the launcher would open by itself anyway
                if (ready && account != null) leaving = true
            }
    ) {
        PlagPhotoBackground(Modifier.fillMaxSize())
        if (started) {
            PlagRevealSound()
            WelcomeStage(
                account = account,
                ready = ready,
                onMicrosoft = {
                    onLoginMicrosoft()
                    leaving = true
                },
                onOther = {
                    onLoginOther()
                    leaving = true
                },
                onSkip = { leaving = true }
            )
        }
    }
}

@Composable
private fun WelcomeStage(
    account: Account?,
    ready: Boolean,
    onMicrosoft: () -> Unit,
    onOther: () -> Unit,
    onSkip: () -> Unit
) {
    val clock = rememberDrawClock()
    val player = remember(account) { account?.let { runCatching { TokitoSystemInfo.player(it) }.getOrNull() } }
    val version by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val facts by produceState<TokitoSystemInfo.GameFacts?>(initialValue = null, version) {
        value = version?.let { current ->
            withContext(Dispatchers.IO) { runCatching { TokitoSystemInfo.game(current) }.getOrNull() }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sideWidth = maxWidth * 0.24f
        Canvas(modifier = Modifier.fillMaxSize()) { drawPlagReveal(clock.longValue) }

        //the stage: the black and white skin and the Plag logo that fills with black and white lava (like the tubes of the
        //downloads), both standing on the ring of light of the reveal
        val small = maxHeight < 340.dp
        val skinHeight = maxHeight * 0.40f
        val logoHeight = maxHeight * 0.45f
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = maxHeight * 0.30f)
                .height(logoHeight),
            horizontalArrangement = Arrangement.spacedBy(26.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Image(
                painter = painterResource(R.drawable.plag_welcome_skin),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(skinHeight)
                    .aspectRatio(0.5f)
                    .graphicsLayer {
                        val part = ((clock.longValue - PLAG_TITLE_LAND_MS - 300L) / 700f).coerceIn(0f, 1f)
                        val ease = 1f - (1f - part) * (1f - part)
                        alpha = ease
                        translationY = (1f - ease) * 36.dp.toPx() + sin(clock.longValue / 1000f * 1.6f) * 2.5.dp.toPx() * part
                    }
            )
            PlagLavaLogo(
                level = plagLavaLevel(clock),
                clock = clock,
                modifier = Modifier.height(logoHeight)
            )
        }

        PlagRevealTitle(
            title = "Bem-vindo",
            subtitle = "ao ${BuildKeys.LAUNCHER_NAME}",
            name = account?.username,
            clock = clock,
            titleSize = if (small) 36.sp else 46.sp,
            subtitleSize = if (small) 14.sp else 17.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
        )

        SideFacts(
            lines = listOf(
                "Launcher" to Brand.versionLabel,
                "Minecraft" to (facts?.minecraft?.takeIf { it.isNotBlank() } ?: "—")
            ),
            fromLeft = true,
            clock = clock,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .width(sideWidth)
        )
        SideFacts(
            lines = listOf(
                "Conta" to (player?.let { stringResource(it.kindRes) } ?: "—"),
                "Mods" to (facts?.mods?.toString() ?: "—")
            ),
            fromLeft = false,
            clock = clock,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
                .width(sideWidth)
        )

        if (ready) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                if (account == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(shape = PlagCorners.buttonShape, onClick = onMicrosoft) {
                            Text(text = stringResource(R.string.tokito_entry_microsoft))
                        }
                        OutlinedButton(
                            shape = PlagCorners.buttonShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            onClick = onOther
                        ) {
                            Text(text = stringResource(R.string.tokito_entry_other))
                        }
                        TextButton(
                            shape = PlagCorners.buttonShape,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                            onClick = onSkip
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

/** The level of the lava of the logo: it starts to fill a little after the title lands and takes about 3.6 seconds to get to 94% */
private fun plagLavaLevel(clock: MutableLongState): Float {
    val part = ((clock.longValue - 500L) / 3600f).coerceIn(0f, 1f)
    val ease = 1f - (1f - part) * (1f - part)
    return ease * 0.94f
}

/** The facts at one side: each one slides in after the title */
@Composable
private fun SideFacts(
    lines: List<Pair<String, String>>,
    fromLeft: Boolean,
    clock: MutableLongState,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEachIndexed { index, (label, value) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val part = ((clock.longValue - PLAG_TITLE_LAND_MS - 900L - index * 150L) / 420f).coerceIn(0f, 1f)
                        alpha = part
                        translationX = (1f - part) * 70.dp.toPx() * (if (fromLeft) -1f else 1f)
                    }
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
