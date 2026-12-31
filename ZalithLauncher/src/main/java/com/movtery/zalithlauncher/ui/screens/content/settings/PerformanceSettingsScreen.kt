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

package com.movtery.zalithlauncher.ui.screens.content.settings

import android.app.ActivityManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import com.movtery.zalithlauncher.setting.unit.floatRange
import com.movtery.zalithlauncher.tokito.TokitoAdpf
import com.movtery.zalithlauncher.tokito.TokitoPerf
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AntiStutterCard
import com.movtery.zalithlauncher.ui.components.CaptureCard
import com.movtery.zalithlauncher.ui.components.SummerCard
import com.movtery.zalithlauncher.ui.components.CleanMenuCard
import com.movtery.zalithlauncher.ui.components.FpsStableCard
import com.movtery.zalithlauncher.ui.components.AnimatedColumn
import com.movtery.zalithlauncher.ui.components.OptimizationPanel
import com.movtery.zalithlauncher.ui.components.PlagBoosterCard
import com.movtery.zalithlauncher.ui.components.TitleAndSummary
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.IntSliderSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCardColumn
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import com.movtery.zalithlauncher.utils.device.DeviceGpuInfo

/**
 * Plag Launcher: the Performance category. Everything about speed, heat and battery is here (it used to be
 * spread over the Renderer and Launcher categories): the Plag Booster, the optimization modes, the graphics and
 * frame options and the experimental ones. Every option has a real effect; the ones that the launcher cannot do
 * are not shown (see the note at the end).
 */
@Composable
fun PerformanceSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?,
    @Suppress("UNUSED_PARAMETER") eventViewModel: EventViewModel,
) {
    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.Performance, settingsScreenKey, false)
    ) { isVisible ->
        AnimatedColumn(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(all = 12.dp),
            isVisible = isVisible
        ) {
            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    PlagBoosterCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top
                    )
                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.plagBoosterAuto,
                        title = stringResource(R.string.plag_booster_auto_title),
                        summary = stringResource(R.string.plag_booster_auto_summary)
                    )
                }
            }

            AnimatedItem { ctx ->
                SettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    position = CardPosition.Single
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(all = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TitleAndSummary(
                            title = stringResource(R.string.tokito_opt_title),
                            summary = stringResource(R.string.tokito_opt_summary),
                            titleStyle = MaterialTheme.typography.titleSmall,
                            summaryStyle = MaterialTheme.typography.labelSmall
                        )
                        OptimizationPanel()
                        DeviceTelemetryPanel(enabled = isVisible)
                        DeviceGpuInfoPanel(enabled = isVisible)
                    }
                }
            }

            AnimatedItem { ctx ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GroupTitle(R.string.perf_group_input)
                    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                        IntSliderSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Single,
                            unit = AllSettings.perfClickDetectionMs,
                            title = stringResource(R.string.perf_click_detection_title),
                            summary = stringResource(R.string.perf_click_detection_summary),
                            valueRange = 50f..100f,
                            suffix = "ms",
                            fineTuningControl = true
                        )
                    }
                }
            }

            AnimatedItem { ctx ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GroupTitle(R.string.perf_group_render)
                    PerformanceGraphicsCards()
                }
            }

            AnimatedItem { ctx ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GroupTitle(R.string.plag_fluid_title)
                    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                        SwitchSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Single,
                            unit = AllSettings.plagAdaptiveUi,
                            title = stringResource(R.string.plag_adaptive_ui_title),
                            summary = stringResource(R.string.plag_adaptive_ui_summary)
                        )
                    }
                }
            }

            AnimatedItem { ctx ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GroupTitle(R.string.perf_group_experimental)
                    PerformanceExperimentalCards()
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(textRes: Int) {
    Text(
        modifier = Modifier
            .padding(start = 8.dp, top = 6.dp)
            .alpha(0.8f),
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelLarge
    )
}

/**
 * The graphics and frame options: rendering mode, vertical sync, clouds, display refresh rate, resolution scale,
 * full screen and the steady clock. The manual FPS limiter is intentionally not exposed. Shared with the game menu.
 */
@Composable
fun PerformanceGraphicsCards() {
    val context = LocalContext.current

    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
        ListSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Top,
            unit = AllSettings.renderer,
            items = Renderers.getRenderers(),
            title = stringResource(R.string.perf_render_mode_title),
            summary = stringResource(R.string.perf_render_mode_summary),
            getItemText = { it.getRendererName() },
            getItemId = { it.getUniqueIdentifier() },
            getItemSummary = { RendererSummaryLayout(it) }
        )

        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Middle,
            unit = AllSettings.perfVsync,
            title = stringResource(R.string.perf_vsync_title),
            summary = stringResource(R.string.perf_vsync_summary)
        )

        IntSliderSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Middle,
            unit = AllSettings.resolutionRatio,
            onValueChange = {
                //the scale only counts with the "Percentage" rule: choosing a value here is asking for it
                if (AllSettings.resolutionRule.getValue() != ResolutionRule.PERCENTAGE) {
                    AllSettings.resolutionRule.save(ResolutionRule.PERCENTAGE)
                }
            },
            title = stringResource(R.string.perf_resolution_title),
            summary = stringResource(R.string.perf_resolution_summary),
            valueRange = AllSettings.resolutionRatio.floatRange,
            suffix = "%",
            fineTuningControl = true
        )

        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Middle,
            unit = AllSettings.gameFullScreen,
            title = stringResource(R.string.settings_renderer_full_screen_title),
            summary = stringResource(R.string.settings_renderer_full_screen_summary)
        )

        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Bottom,
            unit = AllSettings.sustainedPerformance,
            title = stringResource(R.string.settings_renderer_sustained_performance_title),
            summary = stringResource(R.string.settings_renderer_sustained_performance_summary)
        )
    }
}

/**
 * The experimental options (Super Performance, Battery and Max FPS modes) and the engine tuning
 * (touch without delay, fast chunks, performance hints), then the honest note. Shared with the game menu.
 */
@Composable
fun PerformanceExperimentalCards() {
    //Plag r0.2.0: the fix for MobileGlues + Sodium (chunks that vanish, chunks ready before the world, freezes when a chunk loads)
    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Single,
            unit = AllSettings.perfMobileGluesFix,
            title = stringResource(R.string.perf_mgfix_title),
            summary = stringResource(R.string.perf_mgfix_summary)
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    //Plag Launcher r0.2.4: Stable FPS (the band is learned inside the game)
    FpsStableCard(modifier = Modifier.fillMaxWidth())

    Spacer(modifier = Modifier.height(10.dp))

    //Plag Launcher r0.2.2: AntiStutter of the camera (the recording itself is in the Performance menu of the game)
    AntiStutterCard(modifier = Modifier.fillMaxWidth())

    Spacer(modifier = Modifier.height(10.dp))

    //Plag Launcher: the "Clean" menu (launcher home and game menu)
    CleanMenuCard(modifier = Modifier.fillMaxWidth())

    Spacer(modifier = Modifier.height(10.dp))

    //Plag Launcher: Summer mode (cooling) and the optimization of recording and live
    SummerCard(modifier = Modifier.fillMaxWidth())

    Spacer(modifier = Modifier.height(10.dp))

    CaptureCard(modifier = Modifier.fillMaxWidth())

    Spacer(modifier = Modifier.height(10.dp))

    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Top,
            unit = AllSettings.perfSuperMode,
            title = stringResource(R.string.perf_super_title),
            summary = stringResource(R.string.perf_super_summary)
        )
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Middle,
            unit = AllSettings.perfSpeedCap,
            onCheckedChange = { TokitoPerf.setSpeedCap(it) },
            title = stringResource(R.string.perf_speedcap_title),
            summary = stringResource(R.string.perf_speedcap_summary)
        )
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Bottom,
            unit = AllSettings.perfMaxFpsMode,
            onCheckedChange = { TokitoPerf.setMaxFpsMode(it) },
            title = stringResource(R.string.perf_maxfps_title),
            summary = stringResource(R.string.perf_maxfps_summary)
        )
    }

    Text(
        modifier = Modifier
            .padding(start = 8.dp, top = 10.dp, bottom = 2.dp)
            .alpha(0.8f),
        text = stringResource(R.string.perf_group_culling),
        style = MaterialTheme.typography.labelLarge
    )

    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Top,
            unit = AllSettings.perfCullCaves,
            title = stringResource(R.string.perf_cull_caves_title),
            summary = stringResource(R.string.perf_cull_caves_summary)
        )
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Bottom,
            unit = AllSettings.perfCullBiomes,
            title = stringResource(R.string.perf_cull_biomes_title),
            summary = stringResource(R.string.perf_cull_biomes_summary)
        )
    }

    Text(
        modifier = Modifier
            .padding(start = 8.dp, top = 10.dp, bottom = 2.dp)
            .alpha(0.8f),
        text = stringResource(R.string.perf_group_engine),
        style = MaterialTheme.typography.labelLarge
    )

    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Top,
            unit = AllSettings.perfStallLog,
            title = stringResource(R.string.perf_stall_title),
            summary = stringResource(R.string.perf_stall_summary)
        )
        val adpfOk = TokitoAdpf.supported()
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Bottom,
            unit = AllSettings.perfAdpf,
            enabled = adpfOk,
            title = stringResource(R.string.perf_adpf_title),
            summary = stringResource(R.string.perf_adpf_summary) +
                    if (adpfOk) "" else "\n" + stringResource(R.string.perf_adpf_unsupported)
        )
        SwitchSettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Bottom,
            unit = AllSettings.perfSurfaceView,
            title = "SurfaceView experimental",
            summary = "Usa a superfície nativa do Android para renderizar o jogo. Se algum overlay, teclado ou controle não funcionar corretamente, desative esta opção."
        )
    }

    SettingsCardColumn(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Single
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(all = 16.dp)
            ) {
                TitleAndSummary(
                    title = stringResource(R.string.perf_not_available_title),
                    summary = stringResource(R.string.perf_not_available_text),
                    titleStyle = MaterialTheme.typography.titleSmall,
                    summaryStyle = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}



/** GPU identification and conservative renderer guidance; it never changes the selected renderer. */
@Composable
private fun DeviceGpuInfoPanel(enabled: Boolean) {
    val context = LocalContext.current.applicationContext
    val state = produceState<DeviceGpuInfo.Info?>(initialValue = null, key1 = enabled) {
        value = if (enabled) withContext(Dispatchers.IO) { DeviceGpuInfo.detect(context) } else null
    }
    val gpu = state.value
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = "GPU detectada: ${gpu?.renderer?.takeIf { it.isNotBlank() } ?: "Detectando / não disponível"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (gpu?.isMali == true) {
            Text(
                text = "Compatibilidade Mali: prefira renderizadores OpenGL ES compatíveis. Freedreno/Panfrost são destinados a outras famílias de GPU; Zink/Vulkan somente com suporte confirmado.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (gpu != null) {
            Text(
                text = "A seleção de Renderer permanece manual; o Plag não troca o driver automaticamente.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Lightweight launcher-side telemetry. Reads only public Android APIs and readable sysfs/procfs nodes.
 * Missing driver counters are reported as unavailable; no renderer or Minecraft options are changed.
 */
private data class PlagDeviceTelemetry(
    val cpuPercent: Int?,
    val gpuPercent: Int?,
    val ramPercent: Int?,
    val temperatureC: Int?
)

@Composable
private fun DeviceTelemetryPanel(enabled: Boolean) {
    val context = LocalContext.current.applicationContext
    val state = produceState<PlagDeviceTelemetry?>(initialValue = null, key1 = enabled) {
        if (!enabled) {
            value = null
            return@produceState
        }
        var previousCpu = readPlagCpuTicks()
        while (true) {
            delay(1800L)
            value = withContext(Dispatchers.IO) {
                val currentCpu = readPlagCpuTicks()
                val cpuUsage = if (previousCpu != null && currentCpu != null) {
                    val totalDelta = currentCpu.first - previousCpu!!.first
                    val idleDelta = currentCpu.second - previousCpu!!.second
                    if (totalDelta > 0L) {
                        (((totalDelta - idleDelta).coerceAtLeast(0L) * 100L) / totalDelta)
                            .toInt().coerceIn(0, 100)
                    } else null
                } else null
                previousCpu = currentCpu
                readPlagTelemetry(context, cpuUsage)
            }
        }
    }
    val sample = state.value
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "Monitoramento do aparelho",
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            text = "CPU: ${sample?.cpuPercent?.let { "$it%" } ?: "N/D"}   " +
                "GPU: ${sample?.gpuPercent?.let { "$it%" } ?: "N/D"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "RAM: ${sample?.ramPercent?.let { "$it%" } ?: "N/D"}   " +
                "Temperatura: ${sample?.temperatureC?.let { "$it °C" } ?: "N/D"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Atualização a cada 1,8 s. Leituras de GPU dependem do suporte do driver; N/D significa que o Android não disponibilizou o contador.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun readPlagTelemetry(context: android.content.Context, cpuPercent: Int?): PlagDeviceTelemetry {
    val memory = runCatching {
        val manager = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also(manager::getMemoryInfo).let { info ->
            if (info.totalMem > 0L) {
                (((info.totalMem - info.availMem).coerceAtLeast(0L) * 100L) / info.totalMem)
                    .toInt().coerceIn(0, 100)
            } else null
        }
    }.getOrNull()
    return PlagDeviceTelemetry(
        cpuPercent = cpuPercent,
        gpuPercent = readPlagGpuPercent(),
        ramPercent = memory,
        temperatureC = readPlagTemperatureC(context)
    )
}

private fun readPlagCpuTicks(): Pair<Long, Long>? = runCatching {
    val fields = File("/proc/stat").useLines { lines ->
        lines.first().trim().split(Regex("\\s+")).drop(1).mapNotNull(String::toLongOrNull)
    }
    if (fields.size < 4) return@runCatching null
    fields.sum() to (fields[3] + (fields.getOrNull(4) ?: 0L))
}.getOrNull()

/** Mali and Adreno expose different counters, and Android may deny access to all of them. */
private fun readPlagGpuPercent(): Int? {
    val directPaths = listOf(
        "/sys/class/misc/mali0/device/utilization",
        "/sys/devices/platform/mali.0/utilization",
        "/sys/kernel/gpu/gpu_busy",
        "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage"
    )
    for (path in directPaths) {
        val value = runCatching {
            Regex("-?\\d+").find(File(path).readText())?.value?.toIntOrNull()
        }.getOrNull()
        if (value != null && value in 0..100) return value
    }

    val kgslBusy = runCatching {
        val values = File("/sys/class/kgsl/kgsl-3d0/gpubusy").readText()
            .trim().split(Regex("\\s+")).mapNotNull(String::toLongOrNull)
        if (values.size >= 2 && values[1] > 0L) {
            (values[0] * 100L / values[1]).toInt().coerceIn(0, 100)
        } else null
    }.getOrNull()
    if (kgslBusy != null) return kgslBusy

    val devfreq = runCatching { File("/sys/class/devfreq").listFiles().orEmpty() }.getOrDefault(emptyArray())
    for (device in devfreq) {
        if (!device.name.contains("gpu", true) && !device.name.contains("mali", true)) continue
        val load = runCatching {
            Regex("\\d+").find(File(device, "load").readText())?.value?.toIntOrNull()
        }.getOrNull()
        if (load != null && load in 0..100) return load
    }
    return null
}

private fun readPlagTemperatureC(context: android.content.Context): Int? {
    val batteryTemp = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        if (tenths in 1..1000) tenths / 10 else null
    }.getOrNull()
    if (batteryTemp != null) return batteryTemp

    val zones = runCatching { File("/sys/class/thermal").listFiles().orEmpty() }.getOrDefault(emptyArray())
    val readings = zones.filter { it.name.startsWith("thermal_zone") }.mapNotNull { zone ->
        runCatching {
            val type = File(zone, "type").readText().trim()
            if (!type.contains("cpu", true) && !type.contains("gpu", true) &&
                !type.contains("soc", true) && !type.contains("skin", true)) return@runCatching null
            val raw = File(zone, "temp").readText().trim().toIntOrNull() ?: return@runCatching null
            when {
                raw in 1000..150000 -> raw / 1000
                raw in 200..1500 -> raw / 10
                raw in 1..150 -> raw
                else -> null
            }
        }.getOrNull()
    }
    return readings.maxOrNull()
}
