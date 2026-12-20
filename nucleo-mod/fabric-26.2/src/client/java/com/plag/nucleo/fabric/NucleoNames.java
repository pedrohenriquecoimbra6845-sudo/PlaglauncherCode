// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoBadges;
import com.plag.nucleo.NucleoIcons;
import com.plag.nucleo.NucleoLog;
import com.plag.nucleo.NucleoPanel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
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

	/** True once something went wrong, so the game is not bothered again and again. */
	private static boolean broken;

	private static boolean off() {
		return broken || "true".equals(System.getProperty("nucleo.hide"));
	}

	// ------------------------------------------------------------------ tab list

	/**
	 * Decorates the value that PlayerInfo gives for the tab list. It runs every time the list is drawn, so it also
	 * works on servers with TAB/scoreboard plugins: whatever the server wrote (prefix, suffix, colors) is kept in
	 * {@code original} and the pictures are only put before it.
	 */
	public static Component tabList(PlayerInfo info, Component original) {
		if (off() || info == null) {
			return original;
		}
		try {
			String name = info.getProfile().name();
			Component prefix = McIcons.prefix(name);
			if (prefix == null) {
				return original;
			}
			Component base = original != null ? original
					: PlayerTeam.formatNameForTeam(info.getTeam(), Component.literal(name));
			if (hasPicture(base.getString())) {
				return original;
			}
			NucleoLog.once("tab:" + name, "picture put in the tab list for " + name);
			MutableComponent decorated = Component.empty().append(prefix).append(base);
			String role = NucleoBadges.role(name, NucleoBadges.portuguese());
			if (role != null && !base.getString().contains(role)) {
				decorated.append(Component.literal("  " + role).withStyle(ChatFormatting.GRAY));
			}
			return decorated;
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Nucleo] tab list pictures stopped: " + e);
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
			String nick = player.getGameProfile().name();
			Component prefix = McIcons.prefix(nick);
			if (prefix == null) {
				return original;
			}
			NucleoLog.once("tag:" + nick, "picture put above the head of " + nick);
			return Component.empty().append(prefix).append(original);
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
			NucleoLog.once("chat:" + names.get(hit[2]), "picture put in the chat beside " + names.get(hit[2]));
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
