// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which pictures go beside the name of a player (tab list, chat and the name above the head).
 *
 * <p>It works by itself, without any other player having the mod: the launcher picture is shown beside the name of
 * the person who plays with this mod (it is the one launcher that is known for sure), and the badges of the
 * creators are shown beside their nicks for everybody.
 */
public final class NucleoBadges {
    private NucleoBadges() {
    }

    /** nick, picture, role in Portuguese, role in English. */
    private static final String[][] CREATORS = {
            {"PedznbPK", NucleoIcons.BADGE_PLAG, "Dono do Plag Launcher", "Plag Launcher owner"},
            {"Excambaw", NucleoIcons.BADGE_BAW, "Dono do BawMC", "BawMC owner"},
            {"Dubizao", NucleoIcons.BADGE_CREATOR, "Criador de Conteúdo", "Content creator"}
    };

    private static String[] creator(String name) {
        if (name == null) {
            return null;
        }
        String wanted = name.trim();
        for (String[] row : CREATORS) {
            if (row[0].equalsIgnoreCase(wanted)) {
                return row;
            }
        }
        return null;
    }

    /** True when the texts should be in Portuguese (see {@code -Dnucleo.lang}). */
    public static boolean portuguese() {
        return NucleoText.portuguese();
    }

    /** The nicks of the creators (a copy). */
    public static String[] creatorNicks() {
        String[] nicks = new String[CREATORS.length];
        for (int i = 0; i < nicks.length; i++) {
            nicks[i] = CREATORS[i][0];
        }
        return nicks;
    }

    /** The role of a creator ("Dono do Plag Launcher"), or null when the nick is not a creator. */
    public static String role(String name, boolean pt) {
        String[] row = creator(name);
        return row == null ? null : row[pt ? 2 : 3];
    }

    /** The ids of the pictures to show before the name: the launcher in use (only for yourself), then the badge. */
    public static List<String> iconsFor(String player, String own, NucleoResult result) {
        List<String> icons = new ArrayList<String>(2);
        if (player == null || "true".equals(System.getProperty("nucleo.hide"))) {
            return icons;
        }
        if (own != null && result != null && result.launcher != null && own.trim().equalsIgnoreCase(player.trim())) {
            icons.add(result.launcher.id);
        }
        String[] row = creator(player);
        if (row != null) {
            icons.add(row[1]);
        }
        return icons;
    }

    /**
     * Finds the first nick of interest (yourself or a creator) in a line of chat, as a whole word, and tells where
     * it starts. Returns null when there is none. The answer is {start, end, which}, "which" being the index in
     * {@code names}.
     */
    public static int[] findInLine(String line, String[] names) {
        if (line == null || line.length() == 0) {
            return null;
        }
        String lower = line.toLowerCase(Locale.ROOT);
        int[] best = null;
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            if (name == null || name.length() < 3) {
                continue;
            }
            String wanted = name.toLowerCase(Locale.ROOT);
            int from = 0;
            while (true) {
                int at = lower.indexOf(wanted, from);
                if (at < 0) {
                    break;
                }
                int end = at + wanted.length();
                boolean left = at == 0 || !isNameChar(lower.charAt(at - 1));
                boolean right = end >= lower.length() || !isNameChar(lower.charAt(end));
                if (left && right) {
                    if (best == null || at < best[0]) {
                        best = new int[]{at, end, i};
                    }
                    break;
                }
                from = at + 1;
            }
        }
        return best;
    }

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
    }
}
