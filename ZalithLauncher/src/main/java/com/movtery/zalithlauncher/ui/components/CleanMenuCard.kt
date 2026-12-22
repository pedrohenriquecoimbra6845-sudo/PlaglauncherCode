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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.TokitoPerf
import com.movtery.zalithlauncher.ui.theme.PlagCorners

/**
 * Plag Launcher: the card of the "Clean" menu. It picks when the launcher home and the game menu drop the costly effects
 * (blur glass, flowing colors, festival effects): automatically only on an old or weak phone, always, or never.
 * The temperature of the phone is not a reason: nothing is stopped because the phone is hot.
 */
@Composable
fun CleanMenuCard(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val mode = AllSettings.plagCleanMenuMode.state

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PlagCorners.of(16.dp)))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.clean_menu_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.clean_menu_summary),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                R.string.clean_menu_chip_0,
                R.string.clean_menu_chip_1,
                R.string.clean_menu_chip_2
            ).forEachIndexed { value, nameRes ->
                FilterChip(
                    modifier = Modifier.weight(1f),
                    selected = mode == value,
                    onClick = { AllSettings.plagCleanMenuMode.save(value) },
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
                when (mode) {
                    1 -> R.string.clean_menu_desc_1
                    2 -> R.string.clean_menu_desc_2
                    else -> if (TokitoPerf.weakDevice) R.string.clean_menu_desc_0_weak else R.string.clean_menu_desc_0_ok
                }
            ),
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant
        )
    }
}
