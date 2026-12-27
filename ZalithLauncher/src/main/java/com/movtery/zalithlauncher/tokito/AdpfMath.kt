package com.movtery.zalithlauncher.tokito

/**
 * Plag Launcher: the frame duration to report to the ADPF hint session of Android, in nanoseconds.
 *
 * Android moves the CPU speed so that the reported duration gets close to the goal: a duration under the goal tells it
 * that the phone has time to spare, and it may lower the clock. The game has no FPS limit, so "faster than the goal" is
 * not time to spare: it is reported as exactly on the goal. While the camera moves the report is 30% late, so Android
 * raises the speed before the FPS falls.
 */
internal fun adpfReportedNanos(fps: Double, targetNanos: Long, cameraMoving: Boolean): Long {
    val measured = (1_000_000_000.0 / fps.coerceAtLeast(1.0)).toLong()
    val lowest = if (cameraMoving) targetNanos + targetNanos * 3L / 10L else targetNanos
    return maxOf(measured, lowest)
}
