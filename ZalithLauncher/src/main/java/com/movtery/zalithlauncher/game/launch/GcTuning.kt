/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2
 * Modifications Copyright (C) 2026 Plag Launcher contributors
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

package com.movtery.zalithlauncher.game.launch

/**
 * Plag Launcher: JVM options that make the pauses of the Java garbage collector shorter.
 *
 * While the collector pauses, every thread of the game stops, the one that draws the frames too: it is seen as a drop of
 * the FPS for a moment. Without these options the game runs with the defaults of the JVM (Java 8 uses a collector that
 * stops everything to clean the whole memory; the G1 of the newer ones aims for pauses of 200 ms). The values are the G1
 * ones of the official launcher of Minecraft, with smaller regions for the memory of a phone.
 *
 * What the player wrote wins: with a collector chosen in the JVM arguments (of the launcher or of the version) nothing is
 * added, and an option already written keeps the value written. Writing -XX:+UseParallelGC there turns all of this off.
 */
object GcTuning {
    private const val PAUSE_TARGET_MS = 50

    /** G1 needs room to work: under this memory the JVM is left as it is */
    private const val MIN_HEAP_MB = 1024

    /** -XX:+UseG1GC, -XX:+UseZGC, -XX:+UseParallelGC, -XX:-UseSerialGC... */
    private val collectorChoice = Regex("-XX:[+-]Use[A-Za-z0-9]*GC")

    /**
     * @param current the JVM options already written, the new ones go after them
     * @param launchArgs the arguments that come after (the ones of the version of the game)
     * @param heapMb memory given to the game
     */
    fun options(current: List<String>, launchArgs: List<String>, isJdk8: Boolean, heapMb: Int): List<String> {
        val written = current + launchArgs
        if (heapMb < MIN_HEAP_MB || written.any { collectorChoice.matches(it) }) return emptyList()

        val writtenNames = written.filter { it.startsWith("-XX:") }.map(::optionName).toSet()

        val wanted = buildList {
            if (isJdk8) add("-XX:+UseG1GC")
            add("-XX:MaxGCPauseMillis=$PAUSE_TARGET_MS")
            add("-XX:G1ReservePercent=20")
            add("-XX:G1HeapRegionSize=${if (heapMb >= 2048) 32 else 16}M")
        }.filter { optionName(it) !in writtenNames }

        if ("-XX:-UnlockExperimentalVMOptions" in current || "G1NewSizePercent" in writtenNames) return wanted
        //the unlock goes before the experimental option, the JVM reads them in order
        return listOf("-XX:+UnlockExperimentalVMOptions", "-XX:G1NewSizePercent=20") + wanted
    }

    /** "-XX:+Name", "-XX:-Name" and "-XX:Name=value" are all the option "Name" */
    private fun optionName(option: String): String =
        option.removePrefix("-XX:").removePrefix("+").removePrefix("-").substringBefore('=')
}
