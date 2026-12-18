/*
 * Tokito Launcher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com>, the Tokito Launcher creators and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content.home

import com.movtery.zalithlauncher.ui.theme.PlagCorners
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.GreetingVoice
import com.movtery.zalithlauncher.tokito.TokitoGreeting
import com.movtery.zalithlauncher.ui.components.TokitoEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** How long a warrior phrase stays under the title before the next one comes */
private const val PHRASE_MS = 10_000L

/** How often the part of the day is checked while the home screen is open */
private const val PERIOD_CHECK_MS = 30_000L

/**
 * Plag OverFix: the text of the horizontal Mini Wallpaper. The title "Seu Minecraft, Seu Jogo" is always there, over the bottom of
 * the picture, and under it a warrior phrase that changes by itself every few seconds (it fades into the next one). With the
 * voice greeting turned on in the settings it still says "Welcome, <name>! Good night!" and the phrase once, when the launcher
 * opens (after the entry screen) and when the part of the day changes.
 *
 * @param visible whether the home screen is the one that the player is looking at
 */
@Composable
internal fun MiniWallpaperGreeting(visible: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val name = account?.username?.takeIf { it.isNotBlank() } ?: stringResource(R.string.home_greet_player)
    val voiceOn = AllSettings.homeGreetingVoice.state

    var period by remember { mutableStateOf(TokitoGreeting.periodNow()) }
    var firstTime by remember { mutableStateOf(true) }
    var phraseRes by remember { mutableIntStateOf(TokitoGreeting.randomPhrase()) }

    val word = stringResource(period.wordRes)
    val greeting = if (firstTime) {
        stringResource(R.string.home_greet_welcome, name, word)
    } else {
        stringResource(R.string.home_greet_period, name, word)
    }
    val phrase = stringResource(phraseRes)

    //the voice exists only while the player wants it
    var voice by remember { mutableStateOf<GreetingVoice?>(null) }
    DisposableEffect(voiceOn) {
        val created = if (voiceOn) GreetingVoice(context) else null
        voice = created
        onDispose { created?.release() }
    }

    //a new warrior phrase every few seconds, and the part of the day is checked now and then (only while the home screen is open)
    LaunchedEffect(visible) {
        var elapsed = 0L
        while (visible) {
            delay(PHRASE_MS)
            elapsed += PHRASE_MS
            phraseRes = TokitoGreeting.randomPhrase()
            if (elapsed >= PERIOD_CHECK_MS) {
                elapsed = 0L
                val now = TokitoGreeting.periodNow()
                if (now != period) period = now
            }
        }
    }

    //the voice speaks once after the entry screen and again when the part of the day changes
    LaunchedEffect(visible, period, voice) {
        if (!visible) return@LaunchedEffect
        val speaker = voice ?: return@LaunchedEffect
        TokitoEntry.finished.first { it }
        delay(700)
        speaker.speak("$greeting. $phrase")
        firstTime = false
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.72f))
                )
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.home_board_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Crossfade(
                targetState = phraseRes,
                animationSpec = tween(durationMillis = 700),
                label = "board_phrase"
            ) { res ->
                Text(
                    text = stringResource(res),
                    style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
