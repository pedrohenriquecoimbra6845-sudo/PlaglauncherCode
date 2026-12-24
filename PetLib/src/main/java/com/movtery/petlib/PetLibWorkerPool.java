/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0.
 */
package com.movtery.petlib;

/**
 * Controls PetLib's process-lifetime Rust worker pool.
 *
 * Disabling workers does not cancel work: the calling thread completes queued
 * raster tasks sequentially, preserving correctness and avoiding lost jobs.
 */
public final class PetLibWorkerPool {
    private PetLibWorkerPool() {
    }

    public static void setEnabled(boolean enabled) {
        PetLibNative.nativeSetWorkerPoolEnabled(enabled);
    }
}
