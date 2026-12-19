// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * What the Nucleo needs from the game to draw: filled rectangles, text and pictures, in scaled GUI pixels.
 * Each version of the mod only has to write these small methods.
 */
public interface NucleoPainter {
    /** Fills the area from (x1, y1) up to, but not including, (x2, y2) with an ARGB color. */
    void rect(int x1, int y1, int x2, int y2, int argb);

    /** Draws text with the game font (8 pixels tall) with its top left corner at (x, y). */
    void text(String text, int x, int y, int argb);

    /** Width of the text in the game font. */
    int textWidth(String text);

    /**
     * Draws a part of a picture file of the mod ({@code path} is relative to the mod's resources, for example
     * "textures/launchers/plag.png") into the rectangle (x, y, w, h). The part is the rectangle (u, v, srcW, srcH)
     * of a picture that is texW x texH pixels big. Returns false, and draws nothing, when the mod has no such file.
     */
    boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW, int texH);

    /**
     * Draws the picture of a launcher or a badge (see {@link NucleoIcons}) as a size x size square with its top left
     * corner at (x, y). Returns false, and draws nothing, when the mod has no picture with that id.
     */
    default boolean icon(String id, int x, int y, int size) {
        int s = NucleoIcons.PANEL_SIZE;
        return image(NucleoIcons.panelPath(id), x, y, size, size, 0, 0, s, s, s, s);
    }

    /** Width of the screen in scaled GUI pixels. */
    int width();

    /** Height of the screen in scaled GUI pixels. */
    int height();
}
