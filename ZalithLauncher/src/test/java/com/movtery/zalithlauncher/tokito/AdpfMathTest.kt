package com.movtery.zalithlauncher.tokito

import org.junit.Assert.assertEquals
import org.junit.Test

class AdpfMathTest {
    private val target = 10_000_000L //100 FPS

    @Test
    fun aGameFasterThanTheGoalIsReportedOnTheGoal() {
        assertEquals(target, adpfReportedNanos(200.0, target, cameraMoving = false))
    }

    @Test
    fun aSlowGameIsReportedAsItIs() {
        assertEquals(20_000_000L, adpfReportedNanos(50.0, target, cameraMoving = false))
    }

    @Test
    fun aMovingCameraIsReportedThirtyPercentLate() {
        assertEquals(13_000_000L, adpfReportedNanos(100.0, target, cameraMoving = true))
    }
}
