// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import com.plag.nucleo.NucleoEdition;
import com.plag.nucleo.NucleoPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;

/**
 * Replaces the picture "JAVA EDITION" that the game draws under its logo with "PLAG EDITION" (or the name of the
 * launcher in use). The picture is made in memory and put in the place of the game's own.
 */
final class EditionBanner {
	private EditionBanner() {
	}

	private static final Identifier GAME_BANNER = Identifier.withDefaultNamespace("textures/gui/title/edition.png");

	private static AbstractTexture ours;
	private static String shown;
	private static boolean broken;

	/** Makes sure that the banner of the game is ours. Called whenever the title screen opens. */
	static void ensure(Minecraft client) {
		if (broken) {
			return;
		}
		try {
			String name = NucleoEdition.name(NucleoPanel.result());
			if (name == null) {
				return;
			}
			TextureManager textures = client.getTextureManager();
			if (ours != null && name.equals(shown) && textures.getTexture(GAME_BANNER) == ours) {
				return;
			}
			int[] argb = NucleoEdition.pixels(name);
			NativeImage image = new NativeImage(NucleoEdition.WIDTH, NucleoEdition.HEIGHT, false);
			for (int y = 0; y < NucleoEdition.HEIGHT; y++) {
				for (int x = 0; x < NucleoEdition.WIDTH; x++) {
					image.setPixel(x, y, argb[y * NucleoEdition.WIDTH + x]);
				}
			}
			DynamicTexture texture = new DynamicTexture(() -> "plag_nucleo_edition", image);
			textures.register(GAME_BANNER, texture);
			ours = texture;
			shown = name;
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Nucleo] edition banner stopped: " + e);
		}
	}
}
