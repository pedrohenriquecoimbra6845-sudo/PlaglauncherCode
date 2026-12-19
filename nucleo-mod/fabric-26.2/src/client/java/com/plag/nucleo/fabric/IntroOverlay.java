// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoIntro;
import com.plag.nucleo.NucleoLoading;
import com.plag.nucleo.NucleoPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Overlay;

/**
 * The loading screen of the Plag Launcher. It wraps the red Mojang screen: the game's own overlay keeps running
 * (so the loading works as always) and the Plag intro is drawn over it. When the game is ready and the intro is
 * over, it fades away.
 */
final class IntroOverlay extends Overlay {
	private static final long FADE_MS = 500L;

	private final Minecraft client;
	private final Overlay inner;
	private long start = -1L;
	private long fadeStart = -1L;
	private boolean innerDone;
	private boolean released;

	IntroOverlay(Minecraft client, Overlay inner) {
		this.client = client;
		this.inner = inner;
	}

	/** Wraps the overlay that the game shows while it starts. Called once, when the client has started. */
	static void install(Minecraft client) {
		try {
			Overlay current = client.gui.overlay();
			if (current != null && NucleoLoading.enabled()) {
				client.gui.setOverlay(new IntroOverlay(client, current));
			}
		} catch (RuntimeException | LinkageError e) {
			System.err.println("[Nucleo] loading screen stopped: " + e);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickDelta) {
		long now = System.currentTimeMillis();
		if (start < 0L) {
			start = now;
		}
		if (!innerDone) {
			inner.extractRenderState(graphics, mouseX, mouseY, tickDelta);
			if (client.gui.overlay() != this) {
				// the game finished its loading and removed the overlay: stay until the intro is over
				innerDone = true;
				client.gui.setOverlay(this);
			}
		}
		long elapsed = now - start;
		float alpha = 1f;
		if (innerDone && elapsed >= NucleoIntro.DURATION_MS) {
			if (fadeStart < 0L) {
				fadeStart = now;
			}
			alpha = 1f - (now - fadeStart) / (float) FADE_MS;
			if (alpha <= 0f) {
				finish();
				return;
			}
		}
		try {
			NucleoLoading.draw(new McPainter(graphics, client.font), elapsed, alpha, NucleoPanel.result());
		} catch (RuntimeException | LinkageError e) {
			System.err.println("[Nucleo] loading screen stopped: " + e);
			finish();
		}
	}

	private void finish() {
		if (client.gui.overlay() == this) {
			client.gui.setOverlay(null);
		}
		if (!released) {
			released = true;
			try {
				client.getTextureManager().release(McIcons.id(NucleoIntro.SHEET));
			} catch (RuntimeException | LinkageError e) {
				// not important: the picture stays in memory
			}
		}
	}

	@Override
	public boolean isPausing() {
		return inner.isPausing();
	}
}
