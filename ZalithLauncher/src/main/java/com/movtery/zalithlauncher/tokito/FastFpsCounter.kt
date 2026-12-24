/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 */

package com.movtery.zalithlauncher.tokito

/**
 * FPS counter that answers fast: one smoothed value per rendered frame. Call [onFrame] once for every frame that was drawn
 * (for example from a Choreographer.FrameCallback or onDrawFrame). Not wired to the in-game ball: the game draws in native
 * code and has no Java callback per frame, so the ball reads the native frame counter every 50 ms instead (see GameScreen).
 */
class FastFpsCounter {
    private var lastFrameTimeNanos: Long = System.nanoTime()
    private var smoothedFps: Double = 0.0

    // Chame essa função a cada quadro renderizado (ex: Choreographer.FrameCallback ou onDrawFrame)
    fun onFrame(): Int {
        val currentTimeNanos = System.nanoTime()
        val deltaTimeNanos = currentTimeNanos - lastFrameTimeNanos
        lastFrameTimeNanos = currentTimeNanos

        if (deltaTimeNanos <= 0L) return smoothedFps.toInt()

        // Calcula o FPS instantâneo (1 segundo = 1.000.000.000 nanossegundos)
        val instantFps = 1_000_000_000.0 / deltaTimeNanos

        // Suavização leve (EMA) para o número mudar muito rápido, mas ainda ser legível
        // Use 1.0 se quiser o número bruto mudando a cada milissegundo sem nenhum filtro
        val alpha = 0.25
        smoothedFps = if (smoothedFps == 0.0) {
            instantFps
        } else {
            smoothedFps + alpha * (instantFps - smoothedFps)
        }

        return smoothedFps.toInt()
    }
}
