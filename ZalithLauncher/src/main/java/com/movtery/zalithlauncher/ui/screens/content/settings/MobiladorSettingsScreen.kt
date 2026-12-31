/*
 * Plag Launcher - Mobilador settings.
 * Existing input/performance controls are surfaced here without introducing
 * switches that have no effect in the game engine.
 */
package com.movtery.zalithlauncher.ui.screens.content.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedColumn
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.IntSliderSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCardColumn
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.viewmodel.EventViewModel

@Composable
fun MobiladorSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?,
    @Suppress("UNUSED_PARAMETER") eventViewModel: EventViewModel
) {
    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.Mobilador, settingsScreenKey, false)
    ) { isVisible ->
        AnimatedColumn(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(12.dp),
            isVisible = isVisible
        ) {
            Text(
                text = stringResource(R.string.mobilador_group_input),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                SwitchSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Top,
                    unit = AllSettings.perfVsync,
                    title = stringResource(R.string.perf_vsync_title),
                    summary = stringResource(R.string.perf_vsync_summary)
                )
                SwitchSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Top,
                    unit = AllSettings.perfZeroLatencyTouch,
                    title = stringResource(R.string.mobilador_zero_latency_title),
                    summary = stringResource(R.string.mobilador_zero_latency_summary)
                )
                IntSliderSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Middle,
                    unit = AllSettings.mouseLongPressDelay,
                    title = stringResource(R.string.settings_control_mouse_long_press_delay_title),
                    summary = stringResource(R.string.settings_control_mouse_long_press_delay_summary),
                    valueRange = 25f..100f,
                    suffix = "ms",
                    fineTuningControl = true
                )
                SwitchSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Middle,
                    unit = AllSettings.perfAdpf,
                    title = stringResource(R.string.mobilador_adpf_title),
                    summary = stringResource(R.string.mobilador_adpf_summary)
                )
                SwitchSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Middle,
                    unit = AllSettings.showMenuBall,
                    title = stringResource(R.string.mobilador_hide_ball_title),
                    summary = stringResource(R.string.mobilador_hide_ball_summary)
                )
                SwitchSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Middle,
                    unit = AllSettings.gyroscopeSmoothing,
                    title = stringResource(R.string.mobilador_camera_smoothing_title),
                    summary = stringResource(R.string.mobilador_camera_smoothing_summary)
                )
                SwitchSettingsCard(
                    modifier = Modifier.fillMaxWidth(),
                    position = CardPosition.Bottom,
                    unit = AllSettings.perfSpeedCap,
                    title = stringResource(R.string.mobilador_fps_title),
                    summary = stringResource(R.string.mobilador_fps_summary)
                )
            }

            Text(
                text = stringResource(R.string.mobilador_antighosting_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
            )
            Text(
                text = stringResource(R.string.mobilador_antighosting_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}
