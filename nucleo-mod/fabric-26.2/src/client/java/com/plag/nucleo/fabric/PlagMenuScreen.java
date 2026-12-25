// Plag Client - part of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoPainter;
import com.plag.nucleo.PlagCore;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The menu of the client and the HUD editor: everything is drawn and clicked by the shared code. */
final class PlagMenuScreen extends Screen {
	private final PlagCore core;
	/** The painter of the last frame: the clicks need it to measure texts */
	private NucleoPainter painter;

	PlagMenuScreen(PlagCore core) {
		super(Component.literal("Plag Client"));
		this.core = core;
		core.resetEditor();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		painter = new McPainter(graphics, this.font);
		core.drawMenu(painter, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int x = (int) event.x();
		int y = (int) event.y();
		if (painter != null && core.grab(painter, x, y)) {
			return true;
		}
		int result = core.clickMenu(x, y, this.width, this.height, painter);
		if (result == PlagCore.CLOSE) {
			onClose();
		}
		if (result != PlagCore.NOTHING) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		core.release(this.width, this.height);
		return super.mouseReleased(event);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == core.menuKey()) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
