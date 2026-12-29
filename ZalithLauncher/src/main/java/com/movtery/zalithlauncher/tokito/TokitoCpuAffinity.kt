/*
 * Plag Launcher - CPU affinity MAX
 * Adapted from Cryogenic Launcher by RussoViller.
 * Copyright (C) 2026 RussoViller
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 * See https://www.gnu.org/licenses/gpl-3.0.txt.
 */

package com.movtery.zalithlauncher.tokito

import java.io.File

/**
 * Detects heterogeneous CPU clusters and prepares the fixed MAX policy.
 * The native layer intersects the selected CPUs with the process' allowed cpuset.
 */
object TokitoCpuAffinity {
    data class Plan(
        val gameCores: List<Int>,
        val renderCores: List<Int>,
        val description: String
    ) {
        val active: Boolean get() = gameCores.isNotEmpty()

        fun env(): Map<String, String> {
            if (!active) return emptyMap()
            return buildMap {
                put("PLAG_AFFINITY_GAME", gameCores.joinToString(","))
                if (renderCores.isNotEmpty()) {
                    put("PLAG_AFFINITY_RENDER", renderCores.joinToString(","))
                }
            }
        }

        companion object {
            fun empty(reason: String) = Plan(emptyList(), emptyList(), reason)
        }
    }

    fun readCoreScores(sysCpuDir: File = File("/sys/devices/system/cpu")): Map<Int, Long> {
        val cores = sysCpuDir.listFiles()
            ?.mapNotNull { file ->
                Regex("cpu(\\d+)").matchEntire(file.name)
                    ?.groupValues?.get(1)?.toIntOrNull()
            }
            ?.sorted()
            .orEmpty()

        fun read(file: File): Long? = runCatching {
            file.readText().trim().toLong()
        }.getOrNull()?.takeIf { it > 0L }

        val capacities = cores.associateWith { core ->
            read(File(sysCpuDir, "cpu$core/cpu_capacity"))
        }
        val useCapacity = capacities.isNotEmpty() && capacities.values.all { it != null }

        return cores.mapNotNull { core ->
            val score = if (useCapacity) {
                capacities[core]
            } else {
                read(File(sysCpuDir, "cpu$core/cpufreq/cpuinfo_max_freq"))
            }
            score?.let { core to it }
        }.toMap()
    }

    fun maxPlan(scores: Map<Int, Long> = readCoreScores()): Plan {
        if (scores.size < 2) return Plan.empty("topologia da CPU indisponível")
        val slowest = scores.values.minOrNull() ?: return Plan.empty("sem dados de frequência")
        val fastest = scores.values.maxOrNull() ?: return Plan.empty("sem dados de frequência")
        if (slowest == fastest) return Plan.empty("CPU homogênea; afinidade manual desnecessária")

        // Mantém todos os clusters acima do cluster de menor capacidade.
        val performance = scores.filterValues { it > slowest }.keys.sorted()
        if (performance.isEmpty()) return Plan.empty("nenhum núcleo de desempenho detectado")

        // Só reserva o cluster mais rápido se ainda sobrarem ao menos dois núcleos para workers.
        val fastestCores = scores.filterValues { it == fastest }.keys.sorted()
        val render = if (performance.size - fastestCores.size >= 2) fastestCores else emptyList()
        val description = if (render.isEmpty()) {
            "jogo nos núcleos de maior capacidade: ${performance.joinToString(",")}"
        } else {
            "renderização em ${render.joinToString(",")}; demais threads em ${(performance - render.toSet()).joinToString(",")}"
        }
        return Plan(performance, render, description)
    }
}
