// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoIntro;
import com.plag.nucleo.NucleoLoading;
import com.plag.nucleo.NucleoPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Overlay;

/**
 * Draws the Plag intro over the game's real loading overlay.
 *
 * The vanilla LoadingOverlay checks that it is still the active overlay before clearing itself.
 * Temporarily restoring the wrapped overlay while extracting its render state lets that check
 * succeed; the Plag wrapper is then restored for the next frame.
 */
final class IntroOverlay extends Overlay {
    private static final long FADE_MS = 500L;

    private final Minecraft client;
    private Overlay inner;
    private long start = -1L;
    private long fadeStart = -1L;
    private boolean innerDone;
    private boolean released;

    IntroOverlay(Minecraft client, Overlay inner) {
        this.client = client;
        this.inner = inner;
    }

    static void install(Minecraft client) {
        try {
            Overlay current = client.gui.overlay();
            if (current != null && !(current instanceof IntroOverlay) && NucleoLoading.enabled()) {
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

        if (!innerDone && inner != null) {
            // Vanilla checks overlay identity before removing its completed loading overlay.
            if (client.gui.overlay() == this) {
                client.gui.setOverlay(inner);
            }
            inner.extractRenderState(graphics, mouseX, mouseY, tickDelta);

            Overlay after = client.gui.overlay();
            if (after == inner) {
                client.gui.setOverlay(this);
            } else if (after == null) {
                innerDone = true;
                client.gui.setOverlay(this);
            } else if (after != this) {
                // Preserve and wrap a replacement overlay, such as a resource reload.
                inner = after;
                client.gui.setOverlay(this);
            }
        }

        long elapsed = now - start;
        float alpha = 1f;
        // The client-started callback means the title screen is ready. Never let a
        // stale vanilla loading overlay keep the player away from the game menu.
        if (elapsed >= NucleoIntro.DURATION_MS) {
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
        // This wrapper owns the active loading overlay; clear it so Minecraft can
        // reveal the already-created TitleScreen even if vanilla failed to finish.
        if (client.gui.overlay() == this || client.gui.overlay() == inner) {
            client.gui.setOverlay(null);
        }
        if (!released) {
            released = true;
            try {
                client.getTextureManager().release(McIcons.id(NucleoIntro.SHEET));
            } catch (RuntimeException | LinkageError e) {
                // The texture can safely remain cached if release is unavailable.
            }
        }
    }

    @Override
    public boolean isPausing() {
        return inner != null && inner.isPausing();
    }
}
