// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * Keeps the time of the Plag loading screen. The screen is drawn on top of the game's own loading overlay (which
 * keeps doing its work untouched), and only for the overlay that the game shows while it starts: later overlays
 * (a resource reload, for example) are left alone.
 */
public final class NucleoLoadingClock {
    private NucleoLoadingClock() {
    }

    private static Object owner;
    private static long start;
    private static boolean released;

    /**
     * Milliseconds since the first frame of the startup overlay, or -1 when the Plag screen must not be drawn for
     * this overlay (it is turned off, it is not the startup overlay, or the screen is over).
     */
    public static synchronized long elapsed(Object overlay) {
        if (released || overlay == null || !NucleoLoading.enabled()) {
            return -1L;
        }
        long now = System.currentTimeMillis();
        if (owner == null) {
            owner = overlay;
            start = now;
            NucleoLog.once("loading", "loading screen started (video " + NucleoIntro.DURATION_MS + " ms)");
        }
        return owner == overlay ? now - start : -1L;
    }

    /**
     * Called every game tick. Returns true exactly once: when the startup overlay is gone, so the picture sheet can
     * be freed from the graphics memory.
     */
    public static synchronized boolean shouldRelease(boolean overlayShowing) {
        if (owner == null || released || overlayShowing) {
            return false;
        }
        released = true;
        NucleoLog.once("loading-end", "loading screen over");
        return true;
    }

    /** Stops the screen for good (something went wrong while drawing it), so the game's own screen shows. */
    public static synchronized void giveUp() {
        released = true;
    }
}
