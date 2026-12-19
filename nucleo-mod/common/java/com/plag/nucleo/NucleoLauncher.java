// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

import java.util.Locale;

/**
 * A launcher that the Nucleo knows about.
 *
 * <p>Each one has a picture (a PNG file in the mod, see {@link NucleoIcons}). When the file of a launcher is not in
 * the mod, a small colored tag with letters is drawn instead: that tag is made by the mod and is NOT the official
 * logo of the launcher.
 */
public enum NucleoLauncher {
    // Launchers for phones (Android).
    AMETHYST("amethyst", "Amethyst Launcher", "Amethyst", "AMETHYST", "AM", 0xFF8E5BD9, true, "amethyst"),
    CRYOGENIC("cryogenic", "Cryogenic Launcher", "Cryogenic", "CRYOGENIC", "CR", 0xFF3FB5E0, true, "cryogenic"),
    PLAG("plag", "Plag Launcher", "Plag", "PLAG", "P", 0xFF2B2B33, true, "plag", "tokito"),
    CUBIC("cubic", "Cubic Launcher", "Cubic", "CUBIC", "CU", 0xFF2F9E6B, true, "cubic launcher", "cubiclauncher",
            "cubic-launcher"),
    AMBER("amber", "Amber Launcher", "Amber", "AMBER", "AB", 0xFFE0A030, true, "amber launcher", "amberlauncher",
            "amber-launcher"),
    THORIUM("thorium", "Thorium Launcher", "Thorium", "THORIUM", "TH", 0xFF4D7C8A, true, "thorium"),
    MOJO("mojo", "Mojo Launcher", "Mojo", "MOJO", "MJ", 0xFF7A4B2A, true, "mojo"),
    ZALITH1("zalith1", "Zalith Launcher 1", "Zalith 1", "ZALITH 1", "Z1", 0xFF2E6FB7, true, "zalith 1",
            "zalithlauncher1"),
    ZALITH2("zalith2", "Zalith Launcher 2", "Zalith 2", "ZALITH 2", "Z2", 0xFF1F4F94, true, "zalith 2",
            "zalithlauncher2", "zalith"),
    FCL("fcl", "Fold Craft Launcher", "FCL", "FCL", "FC", 0xFFB5651D, true, "fcl", "fold craft", "foldcraft"),

    // Launchers and clients for computers.
    VANILLA("vanilla", "Minecraft Launcher", "Minecraft", "JAVA", "MC", 0xFF3F8F3A, false, "minecraft-launcher",
            "mojang", "vanilla"),
    LUNAR("lunar", "Lunar Client", "Lunar", "LUNAR", "LC", 0xFF3563C9, false, "lunar"),
    BADLION("badlion", "Badlion Client", "Badlion", "BADLION", "BC", 0xFF2A3A55, false, "badlion"),
    HORIZON("horizon", "Horizon Launcher", "Horizon", "HORIZON", "HZ", 0xFF5B3FA8, false, "horizon launcher",
            "horizonlauncher", "horizon-launcher"),
    CMCLIENT("cmclient", "CM Client (1.8)", "CM 1.8", "CM 1.8", "CM", 0xFFC0392B, false, "cmclient", "cm client",
            "cm-client"),
    SKLAUNCHER("sklauncher", "SK Launcher", "SKLauncher", "SK", "SK", 0xFF8A5A2B, false, "sklauncher", "skmedix"),
    TLAUNCHER("tlauncher", "TLauncher", "TLauncher", "TLAUNCHER", "TL", 0xFF5E6B78, false, "tlauncher"),
    ONECLIENT("oneclient", "OneClient", "OneClient", "ONECLIENT", "OC", 0xFF1D8FE1, false, "oneclient", "one client",
            "polyfrost"),
    FLICK("flick", "Flick Client", "Flick", "FLICK", "FL", 0xFFE8742A, false, "flick client", "flickclient",
            "flick-client"),
    DAWN("dawn", "Dawn Client", "Dawn", "DAWN", "DW", 0xFFE0645C, false, "dawn client", "dawnclient", "dawn-client"),
    CURSEFORGE("curseforge", "CurseForge", "CurseForge", "CURSEFORGE", "CF", 0xFFE0642C, false, "curse"),
    MODRINTH("modrinth", "Modrinth App", "Modrinth", "MODRINTH", "MR", 0xFF1FA55A, false, "modrinth", "theseus");

    /** Short internal name, also what a launcher sends in {@code -Dnucleo.launcher=}. */
    public final String id;
    /** Full name, for the game log. */
    public final String fullName;
    /** Short name that fits on the small panel. */
    public final String shortName;
    /** Capital letters (A to Z, 0 to 9, space, dot) for the "... EDITION" banner of the title screen. */
    public final String banner;
    /** One or two capital letters, drawn on the badge. */
    public final String badge;
    /** Badge color (ARGB). */
    public final int color;
    /** True for the launchers that run on a phone. */
    public final boolean android;

    private final String[] words;

    NucleoLauncher(String id, String fullName, String shortName, String banner, String badge, int color,
                   boolean android, String... words) {
        this.id = id;
        this.fullName = fullName;
        this.shortName = shortName;
        this.banner = banner;
        this.badge = badge;
        this.color = color;
        this.android = android;
        this.words = words;
    }

    /** Finds a launcher by its {@link #id}, or null. */
    public static NucleoLauncher byId(String id) {
        if (id == null) {
            return null;
        }
        String wanted = id.trim().toLowerCase(Locale.ROOT);
        for (NucleoLauncher launcher : values()) {
            if (launcher.id.equals(wanted)) {
                return launcher;
            }
        }
        // Old or alternative names ("tokito" is the old name of the Plag Launcher).
        for (NucleoLauncher launcher : values()) {
            for (String word : launcher.words) {
                if (word.equals(wanted)) {
                    return launcher;
                }
            }
        }
        return null;
    }

    /** Finds a launcher whose name appears in the given (lower case) brand text, or null. */
    public static NucleoLauncher byWords(String lowerText) {
        if (lowerText == null || lowerText.length() == 0) {
            return null;
        }
        for (NucleoLauncher launcher : values()) {
            for (String word : launcher.words) {
                if (lowerText.contains(word)) {
                    return launcher;
                }
            }
        }
        return null;
    }
}
