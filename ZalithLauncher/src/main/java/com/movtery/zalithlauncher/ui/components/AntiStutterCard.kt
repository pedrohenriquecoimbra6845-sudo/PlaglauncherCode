/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.AntiStutter
import com.movtery.zalithlauncher.ui.theme.PlagCorners

/**
 * Plag Launcher: the card of the AntiStutter of the camera (see [AntiStutter]).
 *
 * In the game (Performance menu) it has the button "Registrar travadas", which measures the stutters of this phone with each
 * level while the player moves the camera and keeps the best level. In the settings of the launcher the game is not running,
 * so it only shows the level (that can be chosen) and says where the recording is.
 */
@Composable
fun AntiStutterCard(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val level = AllSettings.antiStutterLevel.state
    val report = AllSettings.antiStutterReport.state
    val inGame = AntiStutter.available
    val phase = AntiStutter.phase
    val recording = phase == AntiStutter.Phase.RECORDING

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PlagCorners.of(16.dp)))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.antistutter_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.antistutter_summary),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )

        //the level: chosen by hand, or recorded by the button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val names = listOf(
                R.string.antistutter_chip_0,
                R.string.antistutter_chip_1,
                R.string.antistutter_chip_2,
                R.string.antistutter_chip_3
            )
            names.forEachIndexed { value, nameRes ->
                FilterChip(
                    modifier = Modifier.weight(1f),
                    selected = level == value,
                    enabled = !recording,
                    onClick = { AntiStutter.choose(value) },
                    label = {
                        Text(
                            text = stringResource(nameRes),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
        Text(
            text = stringResource(
                when (level) {
                    0 -> R.string.antistutter_desc_0
                    1 -> R.string.antistutter_desc_1
                    2 -> R.string.antistutter_desc_2
                    else -> R.string.antistutter_desc_3
                }
            ),
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant
        )

        if (!inGame) {
            Text(
                text = stringResource(R.string.antistutter_only_game),
                style = MaterialTheme.typography.bodySmall
            )
        } else if (recording) {
            val rounds = AntiStutter.rounds.coerceAtLeast(1)
            val progress = ((AntiStutter.round - 1).coerceAtLeast(0) + AntiStutter.movedSeconds / 12f) / rounds
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = stringResource(
                    R.string.antistutter_round,
                    AntiStutter.round,
                    AntiStutter.rounds,
                    AntiStutter.roundLevel,
                    AntiStutter.movedSeconds.coerceAtMost(12)
                ),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = stringResource(R.string.antistutter_hint),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
            TextButton(shape = PlagCorners.buttonShape, onClick = { AntiStutter.cancelRecording() }) {
                Text(stringResource(R.string.antistutter_cancel))
            }
        } else {
            Button(
                modifier = Modifier.fillMaxWidth(),
                shape = PlagCorners.buttonShape,
                onClick = { AntiStutter.startRecording() }
            ) {
                Text(stringResource(R.string.antistutter_record))
            }
            Text(
                text = stringResource(R.string.antistutter_hint),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
            if (phase == AntiStutter.Phase.DONE) {
                Text(
                    text = when (AntiStutter.outcome) {
                        AntiStutter.Outcome.IMPROVED ->
                            stringResource(R.string.antistutter_done_improved, AntiStutter.resultLevel, AntiStutter.gainPercent)
                        AntiStutter.Outcome.NO_STUTTER -> stringResource(R.string.antistutter_done_nostutter)
                        AntiStutter.Outcome.LITTLE_DIFFERENCE -> stringResource(R.string.antistutter_done_little)
                        AntiStutter.Outcome.NOT_ENOUGH_MOVEMENT -> stringResource(R.string.antistutter_done_nomove)
                        AntiStutter.Outcome.ERROR -> stringResource(R.string.antistutter_done_error)
                        AntiStutter.Outcome.NONE -> ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (report.isNotBlank()) {
            Text(
                text = stringResource(R.string.antistutter_report, report),
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}
