package com.movtery.zalithlauncher.game.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GcTuningTest {
    private fun options(
        current: List<String> = emptyList(),
        launchArgs: List<String> = emptyList(),
        isJdk8: Boolean = false,
        heapMb: Int = 2048
    ) = GcTuning.options(current, launchArgs, isJdk8, heapMb)

    @Test
    fun java8GetsG1() {
        assertTrue("-XX:+UseG1GC" in options(isJdk8 = true))
    }

    @Test
    fun littleMemoryIsLeftAlone() {
        assertEquals(emptyList<String>(), options(isJdk8 = true, heapMb = 936))
        assertEquals(emptyList<String>(), options(heapMb = 696))
    }

    @Test
    fun newerJavaKeepsItsCollectorAndGetsShortPauses() {
        val result = options()
        assertFalse("-XX:+UseG1GC" in result)
        assertTrue("-XX:MaxGCPauseMillis=50" in result)
    }

    @Test
    fun theRegionSizeFollowsTheMemory() {
        assertTrue("-XX:G1HeapRegionSize=32M" in options(heapMb = 2048))
        assertTrue("-XX:G1HeapRegionSize=16M" in options(heapMb = 1536))
    }

    @Test
    fun unlockComesBeforeTheExperimentalOption() {
        val result = options()
        assertTrue(result.indexOf("-XX:+UnlockExperimentalVMOptions") < result.indexOf("-XX:G1NewSizePercent=20"))
    }

    @Test
    fun aCollectorChosenByThePlayerOrTheVersionWins() {
        assertEquals(emptyList<String>(), options(current = listOf("-XX:+UseParallelGC"), isJdk8 = true))
        assertEquals(emptyList<String>(), options(launchArgs = listOf("-XX:+UseZGC")))
    }

    @Test
    fun aValueAlreadyWrittenIsNotReplaced() {
        val result = options(current = listOf("-XX:MaxGCPauseMillis=100"))
        assertFalse(result.any { it.startsWith("-XX:MaxGCPauseMillis") })
        assertTrue("-XX:G1ReservePercent=20" in result)
    }

    @Test
    fun lockedExperimentalOptionsAreNotAdded() {
        val result = options(current = listOf("-XX:-UnlockExperimentalVMOptions"))
        assertFalse(result.any { it.startsWith("-XX:G1NewSizePercent") })
        assertFalse("-XX:+UnlockExperimentalVMOptions" in result)
    }
}
