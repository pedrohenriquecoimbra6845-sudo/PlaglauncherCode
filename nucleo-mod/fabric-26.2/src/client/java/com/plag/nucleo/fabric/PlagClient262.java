// Plag Client - part of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import com.plag.nucleo.PlagCore;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/** The game side of the client (Minecraft 26.2): key, HUD, crosshair and the switches that touch the game. */
public final class PlagClient262 {
	private static PlagCore core;
	private static boolean keyWasDown;
	private static long keyPressedAt = -1L;
	private static boolean sprintForced;
	private static boolean brightAdded;

	private PlagClient262() {
	}

	static void register() {
		core = new PlagCore(FabricLoader.getInstance().getConfigDir().resolve("plag_client.properties").toFile(),
				FabricLoader.getInstance().getGameDir().toFile());
		ClientTickEvents.END_CLIENT_TICK.register(PlagClient262::tick);
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player == Minecraft.getInstance().player) {
				core.attack(System.currentTimeMillis());
			}
			return InteractionResult.PASS;
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath("plag_nucleo", "plag_hud"), (graphics, delta) -> {
					Minecraft client = Minecraft.getInstance();
					if (client.player == null) {
						return;
					}
					long now = System.currentTimeMillis();
					boolean playing = client.gui.screen() == null;
					core.mouse(playing && client.mouseHandler.isLeftPressed(), playing && client.mouseHandler.isRightPressed(), now);
					//the editor draws the HUD itself
					if (!(client.gui.screen() instanceof PlagMenuScreen && core.editing())) {
						core.drawHud(new McPainter(graphics, client.font), data(client), now);
					}
				});
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, delta) -> {
			Minecraft client = Minecraft.getInstance();
			if (core.customCrosshair() && client.options.getCameraType().isFirstPerson()) {
				core.drawCrosshair(new McPainter(graphics, client.font));
			} else {
				original.extractRenderState(graphics, delta);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> (graphics, delta) -> {
			if (core.on("hud.scoreboard")) {
				original.extractRenderState(graphics, delta);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, original -> (graphics, delta) -> {
			if (core.on("hud.hotbar")) {
				original.extractRenderState(graphics, delta);
			}
		});
	}

	/** Called by SetTimeMixin when the server sends its time. */
	public static void serverTime() {
		if (core != null) {
			core.serverTime(System.currentTimeMillis());
		}
	}

	private static PlagCore.Data data(Minecraft client) {
		PlagCore.Data data = new PlagCore.Data();
		data.fps = client.getFps();
		if (client.getConnection() != null) {
			PlayerInfo info = client.getConnection().getPlayerInfo(client.player.getUUID());
			if (info != null) {
				data.ping = info.getLatency();
			}
		}
		Runtime runtime = Runtime.getRuntime();
		data.ramUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / 1048576L;
		data.ramMaxMb = runtime.maxMemory() / 1048576L;
		for (int i = 0; i < client.player.getInventory().getContainerSize(); i++) {
			ItemStack stack = client.player.getInventory().getItem(i);
			if (stack.getItem() == Items.TOTEM_OF_UNDYING) {
				data.totems += stack.getCount();
			}
		}
		return data;
	}

	private static void tick(Minecraft client) {
		core.poll(System.currentTimeMillis());
		boolean down = InputConstants.isKeyDown(client.getWindow(), core.menuKey());
		boolean playing = client.player != null && client.gui.screen() == null;
		//a short tap opens the menu; holding the key is still the sneak of the game
		if (!playing) {
			keyPressedAt = -1L;
		} else if (down && !keyWasDown) {
			keyPressedAt = System.currentTimeMillis();
		} else if (!down && keyWasDown && keyPressedAt >= 0L && System.currentTimeMillis() - keyPressedAt < 250L) {
			keyPressedAt = -1L;
			client.gui.setScreen(new PlagMenuScreen(core));
		}
		keyWasDown = down;

		if (client.player == null || client.level == null) {
			core.leftWorld();
			brightAdded = false;
			return;
		}
		if (client.player.hurtTime > 0) {
			core.hurt();
		}
		if (core.on("game.sprint") && client.gui.screen() == null) {
			client.options.keySprint.setDown(true);
			sprintForced = true;
		} else if (sprintForced) {
			client.options.keySprint.setDown(false);
			sprintForced = false;
		}
		if (core.on("game.bright")) {
			if (!client.player.hasEffect(MobEffects.NIGHT_VISION)) {
				client.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1000000, 0, false, false, false));
				brightAdded = true;
			}
		} else if (brightAdded) {
			client.player.removeEffect(MobEffects.NIGHT_VISION);
			brightAdded = false;
		}

		boolean boost = core.on("game.fpsboost");
		BlockPos pos = client.player.blockPosition();
		boolean underground = client.level.dimension() == Level.OVERWORLD && pos.getY() < 56
				&& client.level.getBrightness(LightLayer.SKY, pos) == 0;
		option("bob", !core.on("game.bob"), client.options.bobView(), Boolean.FALSE, Boolean::valueOf);
		option("biome", boost || core.on("game.cullbiome"), client.options.biomeBlendRadius(), 0, Integer::valueOf);
		option("vsync", boost, client.options.enableVsync(), Boolean.FALSE, Boolean::valueOf);
		option("shadows", boost, client.options.entityShadows(), Boolean.FALSE, Boolean::valueOf);
		option("distance", underground && core.on("game.cullcave"), client.options.entityDistanceScaling(), 0.5, Double::valueOf);
	}

	/** Holds a video option at a value while a switch is on, and gives the player's own value back after. */
	private static <T> void option(String id, boolean active, OptionInstance<T> option, T value, Function<String, T> parse) {
		String saved = core.get("prev." + id);
		if (active) {
			if (saved == null) {
				core.set("prev." + id, String.valueOf(option.get()));
			}
			if (!value.equals(option.get())) {
				option.set(value);
			}
		} else if (saved != null) {
			option.set(parse.apply(saved));
			core.set("prev." + id, null);
		}
	}
}
