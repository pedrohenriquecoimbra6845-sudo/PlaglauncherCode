// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoLog;
import com.plag.nucleo.NucleoPreload;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;

/**
 * Keeps the "loading terrain" screen of the game open until the chunks around the player are ready (see
 * {@link NucleoPreload}). It only does something when the launcher passes {@code -Dnucleo.preload=<seconds>}, and it
 * gives up for good at the first problem, so the game's own screen keeps working.
 */
public final class PreloadHook {
	private PreloadHook() {
	}

	private static WeakReference<Object> owner = new WeakReference<Object>(null);
	private static NucleoPreload state;
	private static boolean failed;
	private static boolean logged;

	/** Called at the start of every tick of a loading screen. True means: do not let the game close it yet. */
	public static boolean hold(Object screen) {
		if (failed) {
			return false;
		}
		try {
			int max = NucleoPreload.maxSeconds();
			if (max <= 0) {
				return false;
			}
			if (owner.get() != screen) {
				owner = new WeakReference<Object>(screen);
				state = new NucleoPreload(max * 1000L);
			}
			Minecraft mc = Minecraft.getInstance();
			boolean ready = mc.player != null && mc.level != null && mc.levelRenderer != null;
			int chunks = ready ? mc.level.getChunkSource().getLoadedChunksCount() : 0;
			boolean built = ready && mc.levelRenderer.hasRenderedAllSections();
			long now = System.currentTimeMillis();
			boolean hold = state.hold(now, ready, chunks, built);
			if (hold && !logged) {
				logged = true;
				NucleoLog.once("preload", "keeping the loading screen until the chunks are ready (at most " + max + " s)");
			}
			if (!hold && state.released() && state.waited(now) > 0L) {
				NucleoLog.once("preload-end", "chunks ready after " + state.waited(now) + " ms, " + chunks + " chunks");
			}
			return hold;
		} catch (Throwable t) {
			failed = true;
			NucleoLog.once("preload-failed", "chunk preload turned off: " + t);
			return false;
		}
	}
}
