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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.AntiStutter
import com.movtery.zalithlauncher.tokito.FpsStabilizer
import com.movtery.zalithlauncher.ui.theme.PlagCorners

/**
 * Plag Launcher r0.2.4: the card of the "FPS Estável" (see [FpsStabilizer]): the switch and, in the game, the band that it
 * learned, the current FPS and whether the help is active. There is no FPS limit.
 */
@Composable
fun FpsStableCard(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val on = AllSettings.perfFpsStable.state
    val inGame = AntiStutter.available

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PlagCorners.of(16.dp)))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.fpsstable_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Switch(checked = on, onCheckedChange = { AllSettings.perfFpsStable.save(it) })
        }
        Text(
            text = stringResource(R.string.fpsstable_summary),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        if (on) {
            when {
                !inGame -> Text(
                    text = stringResource(R.string.fpsstable_only_game),
                    style = MaterialTheme.typography.bodySmall
                )
                FpsStabilizer.learning || FpsStabilizer.floor <= 0 -> Text(
                    text = stringResource(R.string.fpsstable_learning, FpsStabilizer.learnPercent),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                else -> {
                    val floor = FpsStabilizer.floor
                    Text(
                        text = stringResource(R.string.fpsstable_band, floor, floor + FpsStabilizer.STEP, FpsStabilizer.fps),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (FpsStabilizer.assist > 0) {
                            stringResource(R.string.fpsstable_assist, FpsStabilizer.assist)
                        } else {
                            stringResource(R.string.fpsstable_steady)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}
