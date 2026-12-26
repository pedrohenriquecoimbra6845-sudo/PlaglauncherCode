// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.mojang.blaze3d.platform.NativeImage;
import com.plag.nucleo.NucleoLog;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * "Force skin on servers" of the Plag Launcher: the skin and the cape of the account of the launcher are shown on the
 * player (you), whatever the server (or the session server) says. The launcher gives the files with
 * -Dnucleo.forceSkin=true, -Dnucleo.skinFile=... and -Dnucleo.capeFile=...
 *
 * Only this client sees it: other players keep seeing what the server sends (they would need the mod too).
 */
public final class NucleoSkins {
	private NucleoSkins() {
	}

	private static final Identifier SKIN_ID = Identifier.fromNamespaceAndPath("plag_nucleo", "own_skin");
	private static final Identifier CAPE_ID = Identifier.fromNamespaceAndPath("plag_nucleo", "own_cape");

	/** True once something went wrong, so the game is not bothered again and again. */
	private static boolean broken;
	private static boolean loaded;
	private static ClientAsset.ResourceTexture body;
	private static ClientAsset.ResourceTexture cape;
	private static boolean slim;

	/** Runs every time the game asks for the skin of a player: only the player of this client is changed. */
	public static PlayerSkin apply(PlayerInfo info, PlayerSkin original) {
		if (broken || original == null || info == null) {
			return original;
		}
		try {
			if (!"true".equals(System.getProperty("nucleo.forceSkin"))) {
				return original;
			}
			Minecraft client = Minecraft.getInstance();
			if (client == null || client.getUser() == null) {
				return original;
			}
			String own = client.getUser().getName();
			if (own == null || !own.equalsIgnoreCase(info.getProfile().name())) {
				return original;
			}
			if (!loaded) {
				// textures are made on the thread of the game only; another thread asks again later
				if (!client.isSameThread()) {
					return original;
				}
				load(client);
				loaded = true;
			}
			if (body == null && cape == null) {
				return original;
			}
			ClientAsset.Texture newBody = body != null ? body : original.body();
			ClientAsset.Texture newCape = cape != null ? cape : original.cape();
			PlayerModelType model = body != null ? (slim ? PlayerModelType.SLIM : PlayerModelType.WIDE) : original.model();
			return new PlayerSkin(newBody, newCape, original.elytra(), model, original.secure());
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Nucleo] own skin and cape stopped: " + e);
			return original;
		}
	}

	private static void load(Minecraft client) {
		NativeImage skinImage = read(System.getProperty("nucleo.skinFile"));
		if (skinImage != null) {
			if (skinImage.getHeight() == 64 && skinImage.getWidth() == 64) {
				slim = isSlim(skinImage);
				client.getTextureManager().register(SKIN_ID, new DynamicTexture(() -> "plag_nucleo_own_skin", skinImage));
				body = new ClientAsset.ResourceTexture(SKIN_ID, SKIN_ID);
				NucleoLog.once("skin", "skin of the launcher on the player" + (slim ? " (slim)" : ""));
			} else {
				// the old 64x32 shape would be drawn wrong; the game keeps its own skin
				skinImage.close();
			}
		}
		NativeImage capeImage = read(System.getProperty("nucleo.capeFile"));
		if (capeImage != null) {
			client.getTextureManager().register(CAPE_ID, new DynamicTexture(() -> "plag_nucleo_own_cape", capeImage));
			cape = new ClientAsset.ResourceTexture(CAPE_ID, CAPE_ID);
			NucleoLog.once("cape", "cape of the launcher on the player");
		}
	}

	private static NativeImage read(String file) {
		if (file == null || file.isEmpty()) {
			return null;
		}
		try {
			Path path = Paths.get(file);
			if (!Files.isRegularFile(path)) {
				return null;
			}
			try (InputStream in = Files.newInputStream(path)) {
				return NativeImage.read(in);
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Nucleo] could not read " + file + ": " + e);
			return null;
		}
	}

	/** A slim (3 pixels) arm leaves the last column of the front of the right arm empty. */
	private static boolean isSlim(NativeImage image) {
		for (int y = 20; y < 32; y++) {
			if (((image.getPixel(47, y) >>> 24) & 0xFF) != 0) {
				return false;
			}
		}
		return true;
	}
}
