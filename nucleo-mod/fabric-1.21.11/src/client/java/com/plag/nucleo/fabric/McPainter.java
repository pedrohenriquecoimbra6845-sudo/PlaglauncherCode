// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoPainter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** What the shared code needs from the game to draw (Minecraft 1.21.11). */
final class McPainter implements NucleoPainter {
	private final GuiGraphics graphics;
	private final Font font;

	McPainter(GuiGraphics graphics, Font font) {
		this.graphics = graphics;
		this.font = font;
	}

	@Override
	public void rect(int x1, int y1, int x2, int y2, int argb) {
		graphics.fill(x1, y1, x2, y2, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb) {
		graphics.drawString(font, text, x, y, argb);
	}

	@Override
	public int textWidth(String text) {
		return font.width(text);
	}

	@Override
	public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW, int texH) {
		Identifier id = McIcons.id(path);
		if (!McIcons.exists(id)) {
			return false;
		}
		graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, w, h, srcW, srcH, texW, texH);
		return true;
	}

	@Override
	public int width() {
		return graphics.guiWidth();
	}

	@Override
	public int height() {
		return graphics.guiHeight();
	}
}
