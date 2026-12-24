/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0.
 */
package com.movtery.petlib;

/**
 * Small owner for the Rust FPS counter state.
 *
 * The caller feeds the cumulative Minecraft frame count, not UI redraws,
 * so the measurement remains tied to frames actually rendered by the game.
 */
public final class PetLibFpsCounter implements AutoCloseable {
    private long handle;

    public PetLibFpsCounter() {
        handle = PetLibNative.nativeCreateFpsCounter();
        if (handle == 0L) {
            throw new IllegalStateException("Rust FPS counter could not be initialized.");
        }
    }

    public int tick(long cumulativeFrameCount) {
        final long current = handle;
        if (current == 0L) return -1;
        return PetLibNative.nativeTickFpsCounter(current, cumulativeFrameCount);
    }

    @Override
    public void close() {
        final long current = handle;
        handle = 0L;
        if (current != 0L) {
            PetLibNative.nativeDestroyFpsCounter(current);
        }
    }
}
