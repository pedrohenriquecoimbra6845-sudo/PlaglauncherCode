// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoLog;
import com.plag.nucleo.NucleoPanel;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * The Nucleo (Minecraft 26.2, Fabric): the panel on the title screen, the "PLAG EDITION" banner, the Plag
 * loading screen (a mixin, see LoadingOverlayMixin), the pictures beside the names (tab list, chat, name above
 * the head: mixins too) and the client menu with its HUD (PlagClient262).
 */
public final class NucleoClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		try {
			NucleoLog.once("start", "mod started (Fabric 26.2) | " + NucleoPanel.result());
		} catch (RuntimeException | LinkageError e) {
			System.err.println("[Nucleo] could not detect the launcher: " + e);
		}
		try {
			PlagClient262.register();
		} catch (RuntimeException | LinkageError e) {
			System.err.println("[Nucleo] the client menu is off: " + e);
		}
		ClientTickEvents.END_CLIENT_TICK.register(LoadingHook::tick);
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof TitleScreen) {
				McIcons.reset();
				EditionBanner.ensure(Minecraft.getInstance());
				ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, tickDelta) ->
						NucleoPanel.safeDraw(new McPainter(graphics, Minecraft.getInstance().font)));
			}
		});
	}
}
