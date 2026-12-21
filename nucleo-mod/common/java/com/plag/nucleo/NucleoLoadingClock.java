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
    private static long last;
    private static long shown;
    private static boolean released;

    /** The video never moves forward by more than this between two frames drawn (two frames of the video). */
    public static final long MAX_STEP_MS = 100L;

    /**
     * Milliseconds of the Plag screen shown so far, or -1 when the Plag screen must not be drawn for this overlay (it
     * is turned off, it is not the startup overlay, or the screen is over).
     *
     * <p>The time is the time of the frames that were really drawn, not the clock: while the game loads, its main
     * thread is often busy and a frame can take a second. With the clock, the video would jump over those seconds and
     * only a few of its pictures would ever show. Here a late frame moves the video by {@link #MAX_STEP_MS} at most,
     * so every picture of the 4.5 seconds is drawn, and the video just waits for the game.
     */
    public static synchronized long elapsed(Object overlay) {
        return elapsed(overlay, System.currentTimeMillis());
    }

    /** Same as {@link #elapsed(Object)} with the clock given (so it can be tested). */
    static synchronized long elapsed(Object overlay, long now) {
        if (released || overlay == null || !NucleoLoading.enabled()) {
            return -1L;
        }
        if (owner == null) {
            owner = overlay;
            last = now;
            shown = 0L;
            NucleoLog.once("loading", "loading screen started (video " + NucleoIntro.DURATION_MS + " ms)");
        }
        if (owner != overlay) {
            return -1L;
        }
        long step = now - last;
        last = now;
        if (step > 0L) {
            shown += Math.min(step, MAX_STEP_MS);
        }
        return shown;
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
