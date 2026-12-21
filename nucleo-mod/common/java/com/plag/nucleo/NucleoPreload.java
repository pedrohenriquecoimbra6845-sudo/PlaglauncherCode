// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * Decides how long the game keeps its "loading terrain" screen open, so the chunks around the player are loaded and
 * built before the player can move (and before the first frames of the world are drawn).
 *
 * <p>The game itself only waits for the chunk under the player. Here the screen also waits until no new chunk has
 * arrived for a moment and the game has nothing left to build. The wait never goes past a limit that the launcher
 * gives with {@code -Dnucleo.preload=<seconds>}; without that option the mod does not wait at all.
 *
 * <p>One instance follows one loading screen. It has no dependency on the game, so it can be tested alone.
 */
public final class NucleoPreload {
    /** The screen is never released before this much time in the world (the first chunks need a moment to show). */
    public static final long MIN_MS = 1500L;
    /** Game ticks (20 per second) with no new chunk and nothing left to build, before the screen is released. */
    public static final int QUIET_TICKS = 20;
    private static final int MAX_SECONDS = 30;

    /** The limit in seconds that the launcher asked for (0 = do not wait). */
    public static int maxSeconds() {
        try {
            int value = Integer.getInteger("nucleo.preload", 0).intValue();
            return value < 0 ? 0 : Math.min(value, MAX_SECONDS);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private final long maxMs;
    private final long minMs;
    private final int quietTicks;
    private long start = -1L;
    private int lastChunks = -1;
    private int quiet;
    private boolean done;

    public NucleoPreload(long maxMs) {
        this(maxMs, MIN_MS, QUIET_TICKS);
    }

    public NucleoPreload(long maxMs, long minMs, int quietTicks) {
        this.maxMs = maxMs;
        this.minMs = Math.min(minMs, maxMs);
        this.quietTicks = quietTicks;
    }

    /**
     * Called every tick of the loading screen.
     *
     * @param nowMs        the clock, in milliseconds
     * @param worldReady   the player and the world already exist (before that there is nothing to wait for)
     * @param chunks       how many chunks the client has loaded
     * @param sectionsDone the game has nothing left to build for the chunks it has
     * @return true while the screen must stay open
     */
    public boolean hold(long nowMs, boolean worldReady, int chunks, boolean sectionsDone) {
        if (done || maxMs <= 0L) {
            return false;
        }
        if (!worldReady) {
            return false;
        }
        if (start < 0L) {
            start = nowMs;
        }
        long waited = nowMs - start;
        if (waited >= maxMs) {
            done = true;
            return false;
        }
        if (chunks != lastChunks) {
            lastChunks = chunks;
            quiet = 0;
        } else if (chunks > 0 && sectionsDone) {
            quiet++;
        } else {
            quiet = 0;
        }
        if (waited >= minMs && quiet >= quietTicks) {
            done = true;
            return false;
        }
        return true;
    }

    /** True once the screen was released (by being ready or by the limit). */
    public boolean released() {
        return done;
    }

    /** Milliseconds spent waiting so far, or 0 when the wait did not start. */
    public long waited(long nowMs) {
        return start < 0L ? 0L : nowMs - start;
    }
}
