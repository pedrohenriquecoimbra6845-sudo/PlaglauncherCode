// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo.forge;

import com.plag.nucleo.NucleoBadges;
import com.plag.nucleo.NucleoIcons;
import com.plag.nucleo.NucleoLauncher;
import com.plag.nucleo.NucleoPanel;
import com.plag.nucleo.NucleoResult;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;

/**
 * The pictures of the mod in Minecraft 1.8.9.
 *
 * <p>This version of the game has no custom fonts, so the pictures that go beside the names are letters of the
 * "private use" area (E000 and up) of the game's own unicode font: the mod brings the picture sheet of that page
 * ({@code textures/font/unicode_page_e0.png}) and tells the font how wide those letters are.
 */
final class ForgeIcons {
    private ForgeIcons() {
    }

    private static final long KEEP_NO_MS = 5000L;
    private static final Map<ResourceLocation, Long> CHECKED = new HashMap<ResourceLocation, Long>();
    private static final Map<String, String> PREFIXES = new HashMap<String, String>();
    private static byte[] glyphWidths;
    private static boolean glyphLookupDone;

    static ResourceLocation location(String path) {
        return new ResourceLocation(NucleoIcons.NAMESPACE, path);
    }

    /** True when the mod has this file. Missing files are looked for again after a few seconds. */
    static boolean exists(ResourceLocation location) {
        Long checked = CHECKED.get(location);
        long now = System.currentTimeMillis();
        if (checked != null && (checked.longValue() == 0L || now - checked.longValue() < KEEP_NO_MS)) {
            return checked.longValue() == 0L;
        }
        boolean found;
        try {
            Minecraft.getMinecraft().getResourceManager().getResource(location);
            found = true;
        } catch (IOException e) {
            found = false;
        } catch (RuntimeException e) {
            found = false;
        }
        CHECKED.put(location, Long.valueOf(found ? 0L : now));
        return found;
    }

    /** True when there is a picture to write beside a name for this id. */
    static boolean hasGlyph(String id) {
        return NucleoIcons.glyph(id) != 0 && exists(location(NucleoIcons.fontPath(id)));
    }

    /**
     * Tells the font that the letters of our pictures are 8 pixels wide (the game's table of widths is a byte per
     * letter; "start column in the high half, end column in the low half"). The table is found by its size (65536),
     * so it does not matter what the field is called. Done again whenever the game reloads its resources.
     */
    static void ensureGlyphs() {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        if (font == null) {
            return;
        }
        if (!glyphLookupDone) {
            glyphLookupDone = true;
            for (Field field : FontRenderer.class.getDeclaredFields()) {
                if (field.getType() == byte[].class) {
                    try {
                        field.setAccessible(true);
                        byte[] table = (byte[]) field.get(font);
                        if (table != null && table.length == 65536) {
                            glyphWidths = table;
                            break;
                        }
                    } catch (Exception ignored) {
                        // try the next one
                    }
                }
            }
        }
        if (glyphWidths == null) {
            return;
        }
        String[] ids = NucleoIcons.ids();
        for (int i = 0; i < ids.length; i++) {
            glyphWidths[0xE000 + i] = hasGlyph(ids[i]) ? (byte) 0x0F : 0;
        }
    }

    /** The text to put before the name of a player (white pictures, then back to the normal color), or null. */
    static String prefix(String player) {
        if (player == null || glyphWidths == null) {
            return null;
        }
        String own = Minecraft.getMinecraft().getSession().getUsername();
        String key = player + "|" + own;
        String cached = PREFIXES.get(key);
        if (cached != null) {
            return cached.length() == 0 ? null : cached;
        }
        NucleoResult result = NucleoPanel.result();
        List<String> ids = NucleoBadges.iconsFor(player, own, result);
        StringBuilder text = new StringBuilder();
        for (String id : ids) {
            if (hasGlyph(id)) {
                text.append('\u00a7').append('f').append(NucleoIcons.glyph(id)).append('\u00a7').append('r').append(' ');
            } else {
                NucleoLauncher launcher = NucleoLauncher.byId(id);
                if (launcher != null) {
                    text.append("[").append(launcher.badge).append("] ");
                }
            }
        }
        if (PREFIXES.size() > 256) {
            PREFIXES.clear();
        }
        PREFIXES.put(key, text.toString());
        return text.length() == 0 ? null : text.toString();
    }

    static void reset() {
        CHECKED.clear();
        PREFIXES.clear();
        glyphLookupDone = false;
    }
}
