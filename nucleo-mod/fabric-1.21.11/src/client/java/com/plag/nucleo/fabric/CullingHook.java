// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoLog;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/**
 * The two culling options of the Plag Launcher (Performance page). Both are off unless the launcher passes the property:
 * <ul>
 * <li>{@code -Dnucleo.cullBiomes=true}: the blend of the biome colors (grass, leaves, water) is turned off while you play.
 * Every chunk that is built has to average the colors of the neighbours, and that is a good part of the cost of a chunk, so
 * chunks come faster and the game stutters less when many load at once.</li>
 * <li>{@code -Dnucleo.cullCaves=true}: underground in the Overworld (no sky light, below Y 56) the distance at which entities
 * are drawn drops to the smallest value of the game, so mobs behind the rock are not drawn. Back on the surface it
 * returns to what you chose. The cave culling of the chunks itself is done by the game and is always on.</li>
 * </ul>
 * Your own values of the video settings are put back when you leave the world, and while a screen is open the cave value
 * is put back at once. At the first problem the hook gives up for good and puts everything back.
 */
public final class CullingHook {
	private CullingHook() {
	}

	private static final boolean BIOMES = Boolean.getBoolean("nucleo.cullBiomes");
	private static final boolean CAVES = Boolean.getBoolean("nucleo.cullCaves");
	private static final double CAVE_ENTITY_SCALE = 0.5D;
	private static final int CAVE_MAX_Y = 56;
	/** Ticks (20 per second) that you must stay under the ground, and on the surface, before the value changes */
	private static final int UNDERGROUND_TICKS = 40;
	private static final int SURFACE_TICKS = 20;

	private static boolean failed;
	private static boolean blendSaved;
	private static int savedBlend;
	private static boolean entityLowered;
	private static double savedEntity;
	private static int under;
	private static int over;

	public static void tick(Minecraft mc) {
		if (failed || !(BIOMES || CAVES)) {
			return;
		}
		try {
			if (mc.level == null || mc.player == null) {
				restoreAll(mc);
				return;
			}
			if (BIOMES && !blendSaved) {
				savedBlend = mc.options.biomeBlendRadius().get();
				blendSaved = true;
				if (savedBlend != 0) {
					mc.options.biomeBlendRadius().set(0);
					NucleoLog.once("cull-biomes", "biome blend off (was " + savedBlend + ")");
				}
			}
			if (CAVES) {
				if (mc.screen != null) {
					restoreEntities(mc);
					under = 0;
					over = 0;
					return;
				}
				BlockPos pos = mc.player.blockPosition();
				boolean underground = mc.level.dimension() == Level.OVERWORLD
						&& pos.getY() < CAVE_MAX_Y
						&& mc.level.getBrightness(LightLayer.SKY, pos) <= 0;
				if (underground) {
					over = 0;
					if (under < UNDERGROUND_TICKS) {
						under++;
					}
					if (!entityLowered && under >= UNDERGROUND_TICKS) {
						savedEntity = mc.options.entityDistanceScaling().get();
						entityLowered = true;
						if (savedEntity > CAVE_ENTITY_SCALE) {
							mc.options.entityDistanceScaling().set(CAVE_ENTITY_SCALE);
							NucleoLog.once("cull-caves", "underground: entities drawn at the shortest distance");
						}
					}
				} else {
					under = 0;
					if (over < SURFACE_TICKS) {
						over++;
					}
					if (entityLowered && over >= SURFACE_TICKS) {
						restoreEntities(mc);
					}
				}
			}
		} catch (RuntimeException | LinkageError e) {
			failed = true;
			try {
				restoreAll(mc);
			} catch (RuntimeException | LinkageError ignored) {
				// nothing else to do
			}
			NucleoLog.once("cull-fail", "culling turned off after an error: " + e);
		}
	}

	private static void restoreEntities(Minecraft mc) {
		if (entityLowered) {
			entityLowered = false;
			if (savedEntity > CAVE_ENTITY_SCALE) {
				mc.options.entityDistanceScaling().set(savedEntity);
			}
		}
	}

	private static void restoreAll(Minecraft mc) {
		restoreEntities(mc);
		under = 0;
		over = 0;
		if (blendSaved) {
			blendSaved = false;
			if (savedBlend != 0) {
				mc.options.biomeBlendRadius().set(savedBlend);
			}
		}
	}
}
