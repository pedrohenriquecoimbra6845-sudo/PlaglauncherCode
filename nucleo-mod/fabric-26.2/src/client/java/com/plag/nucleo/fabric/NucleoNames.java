// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoBadges;
import com.plag.nucleo.NucleoIcons;
import com.plag.nucleo.NucleoPanel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;

/** Puts the pictures beside the names of the players: tab list, chat and the name above the head. */
public final class NucleoNames {
	private NucleoNames() {
	}

	private static final Map<PlayerInfo, Component> APPLIED = new WeakHashMap<>();

	/** True once something went wrong, so the game is not bothered again and again. */
	private static boolean broken;

	private static boolean off() {
		return broken || "true".equals(System.getProperty("nucleo.hide"));
	}

	// ------------------------------------------------------------------ tab list

	/** Called every tick: gives the players of interest a display name with the pictures. */
	static void tick(Minecraft client) {
		if (off()) {
			return;
		}
		try {
			ClientPacketListener connection = client.getConnection();
			if (connection == null) {
				APPLIED.clear();
				return;
			}
			boolean pt = NucleoBadges.portuguese();
			for (PlayerInfo info : connection.getOnlinePlayers()) {
				String name = info.getProfile().name();
				Component prefix = McIcons.prefix(name);
				if (prefix == null) {
					continue;
				}
				Component current = info.getTabListDisplayName();
				if (current != null && current == APPLIED.get(info)) {
					continue; // already done
				}
				Component base = current != null ? current
						: PlayerTeam.formatNameForTeam(info.getTeam(), Component.literal(name));
				MutableComponent mine = Component.empty().append(prefix).append(base);
				String role = NucleoBadges.role(name, pt);
				if (role != null) {
					mine.append(Component.literal("  " + role).withStyle(ChatFormatting.GRAY));
				}
				info.setTabListDisplayName(mine);
				APPLIED.put(info, mine);
			}
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Nucleo] tab list pictures stopped: " + e);
		}
	}

	/**
	 * Decorates the value returned by PlayerInfo itself. This is important on servers that use TAB/scoreboard
	 * plugins: their prefix and suffix are already present in original, and our badge is added without replacing them.
	 */
	public static Component tabList(PlayerInfo info, Component original) {
		if (off() || info == null) {
			return original;
		}
		try {
			String name = info.getProfile().name();
			Component base = original != null ? original
					: PlayerTeam.formatNameForTeam(info.getTeam(), Component.literal(name));
			if (hasPicture(base.getString())) {
				return base;
			}
			Component prefix = McIcons.prefix(name);
			if (prefix == null) {
				return base;
			}
			MutableComponent decorated = Component.empty().append(prefix).append(base);
			String role = NucleoBadges.role(name, NucleoBadges.portuguese());
			if (role != null && !base.getString().contains(role)) {
				decorated.append(Component.literal("  " + role).withStyle(ChatFormatting.GRAY));
			}
			return decorated;
		} catch (RuntimeException | LinkageError e) {
			System.err.println("[Nucleo] tab list decoration skipped: " + e);
			return original;
		}
	}

	// ------------------------------------------------------------------ name above the head

	/** The name that is shown above the head of a player, with the pictures before it. */
	public static Component nameTag(Player player, Component original) {
		if (off() || original == null) {
			return original;
		}
		try {
			if (startsWithPicture(original.getString())) {
				return original;
			}
			Component prefix = McIcons.prefix(player.getGameProfile().name());
			return prefix == null ? original : Component.empty().append(prefix).append(original);
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Nucleo] name tag pictures stopped: " + e);
			return original;
		}
	}

	// ------------------------------------------------------------------ chat

	/** A line of chat with the pictures put right before the first nick of interest (yourself or a creator). */
	public static Component chat(Component message) {
		if (off() || message == null) {
			return message;
		}
		try {
			String line = message.getString();
			if (line.isEmpty() || hasPicture(line)) {
				return message;
			}
			String own = Minecraft.getInstance().getUser().getName();
			List<String> names = new ArrayList<>();
			names.add(own);
			for (String nick : NucleoBadges.creatorNicks()) {
				names.add(nick);
			}
			int[] hit = NucleoBadges.findInLine(line, names.toArray(new String[0]));
			if (hit == null) {
				return message;
			}
			Component prefix = McIcons.prefix(names.get(hit[2]));
			if (prefix == null) {
				return message;
			}
			return insertAt(message, hit[0], prefix);
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Nucleo] chat pictures stopped: " + e);
			return message;
		}
	}

	/** Rebuilds the message (keeping every style) with {@code extra} inserted at the given letter. */
	private static Component insertAt(Component message, int at, Component extra) {
		List<Object[]> parts = new ArrayList<>();
		message.visit((style, text) -> {
			parts.add(new Object[]{style, text});
			return java.util.Optional.empty();
		}, Style.EMPTY);
		MutableComponent result = Component.empty();
		int position = 0;
		boolean done = false;
		for (Object[] part : parts) {
			Style style = (Style) part[0];
			String text = (String) part[1];
			if (!done && at < position + text.length()) {
				int cut = at - position;
				if (cut > 0) {
					result.append(Component.literal(text.substring(0, cut)).withStyle(style));
				}
				result.append(extra);
				result.append(Component.literal(text.substring(cut)).withStyle(style));
				done = true;
			} else {
				result.append(Component.literal(text).withStyle(style));
			}
			position += text.length();
		}
		if (!done) {
			result.append(extra);
		}
		return result;
	}

	private static boolean startsWithPicture(String text) {
		return !text.isEmpty() && isPicture(text.charAt(0));
	}

	private static boolean hasPicture(String text) {
		for (int i = 0; i < text.length(); i++) {
			if (isPicture(text.charAt(i))) {
				return true;
			}
		}
		return false;
	}

	private static boolean isPicture(char c) {
		return c >= 0xE000 && c < 0xE000 + NucleoIcons.count();
	}
}
