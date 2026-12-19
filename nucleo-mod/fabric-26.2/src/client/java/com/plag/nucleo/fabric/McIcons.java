// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.fabric;

import com.plag.nucleo.NucleoBadges;
import com.plag.nucleo.NucleoIcons;
import com.plag.nucleo.NucleoLauncher;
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
	private static final long KEEP_NO_MS = 5000L;
	private static final Component EMPTY_PREFIX = Component.empty();

	/** id -> 0 when the file exists, otherwise the time when it was found missing (looked at again later). */
	private static final Map<Identifier, Long> CHECKED = new HashMap<>();
	private static final Map<String, Component> PREFIXES = new HashMap<>();

	static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(NucleoIcons.NAMESPACE, path);
	}

	/** True when the mod has this file. Missing files are looked for again after a few seconds. */
	static boolean exists(Identifier id) {
		Long checked = CHECKED.get(id);
		long now = System.currentTimeMillis();
		if (checked != null && (checked == 0L || now - checked < KEEP_NO_MS)) {
			return checked == 0L;
		}
		boolean found = false;
		try {
			found = Minecraft.getInstance().getResourceManager().getResource(id).isPresent();
		} catch (RuntimeException ignored) {
			// the resources are not ready yet
		}
		CHECKED.put(id, found ? 0L : now);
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
			return Component.literal("[" + launcher.badge + "]").withStyle(Style.EMPTY.withColor(launcher.color & 0xFFFFFF));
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
		Component cached = PREFIXES.get(key);
		if (cached != null) {
			return cached;
		}

		NucleoResult result = NucleoPanel.result();
		List<String> ids = NucleoBadges.iconsFor(player, own, result);
		MutableComponent built = Component.empty();
		for (String iconId : ids) {
			MutableComponent picture = icon(iconId);
			if (!picture.getString().isEmpty()) {
				built.append(picture).append(Component.literal(" "));
			}
		}

		// IMPORTANT: Do not cache an empty result. Launcher detection and resource loading can finish
		// after the first player-name render; caching "no icon" permanently hid every later badge.
		if (built.getSiblings().isEmpty() && built.getString().isEmpty()) {
			return null;
		}
		if (PREFIXES.size() > 256) {
			PREFIXES.clear();
		}
		PREFIXES.put(key, built);
		return built;
	}

	/** Forget what was learned (the pictures may have changed after a resource reload). */
	static void reset() {
		CHECKED.clear();
		PREFIXES.clear();
	}
}
