// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoIntro;
import com.plag.nucleo.NucleoLoading;
import com.plag.nucleo.NucleoLoadingClock;
import com.plag.nucleo.NucleoPanel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;

/**
 * The Plag loading screen. It does NOT replace the game's loading overlay (that made the game wait forever, because
 * the overlay is what finishes the loading): the game's overlay runs untouched and, after it has drawn itself, the
 * mixin LoadingOverlayMixin calls {@link #draw} to paint the Plag intro on top of it.
 */
public final class LoadingHook {
	private LoadingHook() {
	}

	/** Called by the mixin after the game's loading overlay has drawn a frame. */
	public static void draw(Object overlay, GuiGraphicsExtractor graphics) {
		try {
			long elapsed = NucleoLoadingClock.elapsed(overlay);
			if (elapsed < 0L) {
				return;
			}
			NucleoLoading.draw(new McPainter(graphics, Minecraft.getInstance().font), elapsed, 1f, NucleoPanel.result());
		} catch (RuntimeException | LinkageError e) {
			// whatever happens here, the game's own screen must keep working
			NucleoLoadingClock.giveUp();
			System.err.println("[Nucleo] loading screen stopped: " + e);
		}
	}

	/** Called every tick: frees the picture sheet of the video once the loading is over. */
	static void tick(Minecraft client) {
		try {
			if (NucleoLoadingClock.shouldRelease(client.gui.overlay() != null)) {
				client.getTextureManager().release(McIcons.id(NucleoIntro.SHEET));
			}
		} catch (RuntimeException | LinkageError e) {
			// not important: the picture just stays in memory
		}
	}
}
