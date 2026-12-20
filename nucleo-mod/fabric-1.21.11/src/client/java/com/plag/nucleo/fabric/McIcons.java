// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoBadges;
import com.plag.nucleo.NucleoIcons;
import com.plag.nucleo.NucleoLauncher;
import com.plag.nucleo.NucleoLog;
import com.plag.nucleo.NucleoPanel;
import com.plag.nucleo.NucleoResult;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** The pictures of the mod as game objects: texture ids, and letters of the font "icons" for the names. */
final class McIcons {
	private McIcons() {
	}

	private static final Style FONT_STYLE = Style.EMPTY.withFont(
			new FontDescription.Resource(Identifier.fromNamespaceAndPath(NucleoIcons.NAMESPACE, "icons")));
	private static final long RETRY_MISSING_MS = 5000L;
	/** Answers are kept only for a while, so a late launcher detection or a late resource load fixes itself. */
	private static final long KEEP_MS = 20000L;
	private static final long KEEP_NONE_MS = 2000L;

	/** id -> 0 when the file exists, otherwise the time when it was found missing (looked at again later). */
	private static final Map<Identifier, Long> CHECKED = new HashMap<>();
	private static final Map<String, Long> WHEN = new HashMap<>();
	private static final Map<String, Component> PREFIXES = new HashMap<>();

	static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(NucleoIcons.NAMESPACE, path);
	}

	/** True when the mod has this file. Missing files are looked for again after a few seconds. */
	static boolean exists(Identifier id) {
		Long checked = CHECKED.get(id);
		long now = System.currentTimeMillis();
		if (checked != null && (checked == 0L || now - checked < RETRY_MISSING_MS)) {
			return checked == 0L;
		}
		boolean found = false;
		try {
			found = Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
		} catch (RuntimeException ignored) {
			// the resources are not ready yet
		}
		CHECKED.put(id, found ? 0L : now);
		if (!found) {
			NucleoLog.once("missing:" + id, "file not found in the mod: " + id);
		}
		return found;
	}

	/** One picture, written with the font; a colored tag with letters when the mod has no picture for it. */
	static MutableComponent icon(String id) {
		char glyph = NucleoIcons.glyph(id);
		if (glyph != 0 && exists(id(NucleoIcons.fontPath(id)))) {
			return Component.literal(String.valueOf(glyph)).withStyle(FONT_STYLE);
		}
		NucleoLauncher launcher = NucleoLauncher.byId(id);
		if (launcher != null) {
			return Component.literal("[" + launcher.badge + "]")
					.withStyle(Style.EMPTY.withColor(NucleoIcons.tagColor(launcher.color)));
		}
		return Component.empty();
	}

	/** The pictures that go before the name of this player, with a space after each, or null when there are none. */
	static Component prefix(String player) {
		if (player == null) {
			return null;
		}
		String own = Minecraft.getInstance().getUser().getName();
		String key = player + "|" + own;
		long now = System.currentTimeMillis();
		Long when = WHEN.get(key);
		if (when != null) {
			Component cached = PREFIXES.get(key);
			if (cached == null ? now - when < KEEP_NONE_MS : now - when < KEEP_MS) {
				return cached;
			}
		}
		NucleoResult result = NucleoPanel.result();
		List<String> ids = NucleoBadges.iconsFor(player, own, result);
		MutableComponent built = Component.empty();
		boolean any = false;
		for (String id : ids) {
			MutableComponent picture = icon(id);
			if (!picture.getString().isEmpty()) {
				built.append(picture).append(Component.literal(" "));
				any = true;
			}
		}
		if (WHEN.size() > 256) {
			WHEN.clear();
			PREFIXES.clear();
		}
		WHEN.put(key, now);
		if (!any) {
			PREFIXES.remove(key);
			return null;
		}
		PREFIXES.put(key, built);
		NucleoLog.once("prefix:" + player, "pictures for " + player + ": " + ids + " | " + result);
		return built;
	}

	/** Forget what was learned (the pictures may have changed after a resource reload). */
	static void reset() {
		CHECKED.clear();
		PREFIXES.clear();
		WHEN.clear();
	}
}
