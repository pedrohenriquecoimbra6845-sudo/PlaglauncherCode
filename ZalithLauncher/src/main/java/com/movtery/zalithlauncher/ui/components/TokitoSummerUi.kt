/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.PlagFluid
import com.movtery.zalithlauncher.tokito.TokitoCapture
import com.movtery.zalithlauncher.tokito.TokitoPerf
import com.movtery.zalithlauncher.tokito.TokitoSummer
import com.movtery.zalithlauncher.ui.theme.PlagCorners

/**
 * Plag Launcher: the launcher side of the Summer mode. While it is on (and the Rest mode is not), the screen brightness is held
 * low and the window goes back to the refresh rate that Android chooses. The Rest mode has its own brightness and wins while
 * it is on; the effect is keyed on both, so it comes back by itself when the Rest mode ends.
 */
@Composable
fun PlagSummerEffect() {
    val on = TokitoSummer.on()
    val resting = TokitoPerf.resting
    val context = LocalContext.current
    DisposableEffect(on, resting) {
        val activity = context.summerActivityOrNull()
        if (on && !resting && activity != null) {
            val window = activity.window
            TokitoSummer.applyBrightness(window, activity)
            PlagFluid.clearWindowRate(window)
            onDispose {
                TokitoSummer.clearBrightness(window)
                //pins the highest rate again unless the Summer mode is still on (see PlagFluid.applyMaxHz)
                PlagFluid.applyMaxHz(activity)
            }
        } else {
            onDispose { }
        }
    }
}

/** The card of the Summer mode (launcher settings and the Performance menu of the game) */
@Composable
fun SummerCard(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PlagCorners.of(16.dp)))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.plag_summer_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        SummerSwitchRow(
            text = stringResource(R.string.plag_summer_switch),
            checked = TokitoSummer.on(),
            onChange = { AllSettings.plagSummerMode.save(it) }
        )
        Text(
            text = stringResource(R.string.plag_summer_summary),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
    }
}

/** The card of the recording and live optimization */
@Composable
fun CaptureCard(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PlagCorners.of(16.dp)))
            .background(cs.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.plag_capture_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(
                if (TokitoCapture.autoDetectSupported) R.string.plag_capture_summary_new else R.string.plag_capture_summary_old
            ),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        Text(
            text = stringResource(
                if (TokitoCapture.active()) R.string.plag_capture_status_on else R.string.plag_capture_status_off
            ),
            style = MaterialTheme.typography.labelMedium,
            color = if (TokitoCapture.active()) cs.primary else cs.onSurfaceVariant
        )
        SummerSwitchRow(
            text = stringResource(R.string.plag_capture_light_ui),
            checked = AllSettings.plagCaptureLight.state,
            onChange = { AllSettings.plagCaptureLight.save(it) }
        )
        Text(
            text = stringResource(R.string.plag_capture_light_ui_summary),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        if (!TokitoCapture.autoDetectSupported) {
            SummerSwitchRow(
                text = stringResource(R.string.plag_capture_manual),
                checked = TokitoCapture.manual,
                onChange = { TokitoCapture.manual = it }
            )
            Text(
                text = stringResource(R.string.plag_capture_manual_summary),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SummerSwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private tailrec fun Context.summerActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.summerActivityOrNull()
    else -> null
}
