// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * The pictures of the mod: one per launcher, plus the badges of the creators.
 *
 * <p>The launcher pictures are PNG files that the owner of the project puts in {@code nucleo-mod/common/icons}.
 * The script {@code nucleo-mod/tools/make_icons.py} turns them into the sizes that the game needs (and writes the
 * font that puts them beside the names). A launcher without a picture gets a small colored tag with letters.
 */
public final class NucleoIcons {
    private NucleoIcons() {
    }

    /** Where the pictures live inside the mod (the resource domain of the mod). */
    public static final String NAMESPACE = "plag_nucleo";

    /** Size, in pixels, of the pictures for the panels (the script that makes them uses the same number). */
    public static final int PANEL_SIZE = 24;
    /** Size, in pixels, of the pictures of the font (the letters beside the names). */
    public static final int FONT_SIZE = 18;

    public static final String BADGE_PLAG = "badge_plag";
    public static final String BADGE_BAW = "badge_baw";
    public static final String BADGE_CREATOR = "badge_creator";

    /**
     * Every picture, in a fixed order: the position decides the private-use letter of the font that is used to
     * write the picture beside a name. The script that makes the pictures reads this list, so keep the markers.
     */
    // ICON-IDS-BEGIN
    private static final String[] IDS = {
            "amethyst", "cryogenic", "plag", "cubic", "amber", "thorium", "mojo", "zalith1", "zalith2", "fcl",
            "vanilla", "lunar", "badlion", "horizon", "cmclient", "sklauncher", "tlauncher", "oneclient", "flick",
            "dawn", "curseforge", "modrinth",
            "badge_plag", "badge_baw", "badge_creator"
    };
    // ICON-IDS-END

    /** How many pictures there are. */
    public static int count() {
        return IDS.length;
    }

    /** All the ids (a copy). */
    public static String[] ids() {
        return IDS.clone();
    }

    /** The letter (private use area) that shows the picture in the font "icons", or 0 for an unknown id. */
    public static char glyph(String id) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(id)) {
                return (char) (0xE000 + i);
            }
        }
        return 0;
    }

    /** Path of the picture for the panels, relative to the folder of the mod's resources. */
    public static String panelPath(String id) {
        return "textures/launchers/" + id + ".png";
    }

    /** Path of the (smaller) picture that the font uses, relative to the folder of the mod's resources. */
    public static String fontPath(String id) {
        return "textures/font/" + id + ".png";
    }

    /**
     * The color (RGB, no alpha) for the little letter tag that is written when the mod has no picture of a launcher.
     * Dark colors are lightened, because chat and tab list are drawn on dark backgrounds.
     */
    public static int tagColor(int argb) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int c = (argb >> shift) & 0xFF;
            c = c + (int) Math.round((255 - c) * 0.6);
            result |= (c & 0xFF) << shift;
        }
        return result;
    }
}
