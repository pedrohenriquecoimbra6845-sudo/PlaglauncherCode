// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * The small banner under the Minecraft logo on the title screen. The game says "JAVA EDITION" there; with the mod
 * it says "PLAG EDITION", or "<launcher> EDITION" with the name of the launcher that is in use.
 *
 * <p>The banner is a picture drawn here with the tiny font of the mod, so it can say any name without a file for
 * each one. The picture has twice the pixels of the game's own (256 x 28 for a 128 x 14 banner): the game stretches
 * it into the same place, and the letters can be a little bigger and sharper.
 */
public final class NucleoEdition {
    private NucleoEdition() {
    }

    /** Size of the banner on the screen (the same as the game's own picture). */
    public static final int GUI_WIDTH = 128;
    public static final int GUI_HEIGHT = 14;
    /** Size of the picture that is made (twice as many pixels, in each direction). */
    public static final int WIDTH = GUI_WIDTH * 2;
    public static final int HEIGHT = GUI_HEIGHT * 2;

    private static final int TOP = 0xFFFFE27A;
    private static final int BOTTOM = 0xFFF0A92B;
    private static final int SHADOW = 0xFF4A3508;

    /**
     * The name for the banner ("PLAG"), or null when the banner of the game must stay as it is (the official
     * launcher, or the option {@code -Dnucleo.edition=false}).
     */
    public static String name(NucleoResult result) {
        if ("false".equals(System.getProperty("nucleo.edition")) || "true".equals(System.getProperty("nucleo.hide"))) {
            return null;
        }
        if (result == null || result.launcher == null) {
            return "PLAG";
        }
        if (result.launcher == NucleoLauncher.VANILLA) {
            return null;
        }
        return result.launcher.banner;
    }

    /** The banner as ARGB pixels (row by row, {@link #WIDTH} x {@link #HEIGHT}) for "NAME EDITION". */
    public static int[] pixels(String name) {
        int[] argb = new int[WIDTH * HEIGHT];
        String text = (name == null ? "PLAG" : name) + " EDITION";
        int scale = 4;
        while (scale > 1 && (NucleoFont.width(text) + 1) * scale + 2 > WIDTH) {
            scale--;
        }
        int textWidth = NucleoFont.width(text) * scale;
        int textHeight = 5 * scale;
        int x = (WIDTH - textWidth) / 2;
        int y = (HEIGHT - textHeight - scale) / 2;
        Buffer shadow = new Buffer(argb);
        drawScaled(shadow, text, x + scale / 2 + 1, y + scale / 2 + 1, scale, SHADOW);
        for (int row = 0; row < textHeight; row++) {
            int color = mix(TOP, BOTTOM, textHeight <= 1 ? 0 : row / (double) (textHeight - 1));
            Buffer line = new Buffer(argb);
            line.minY = y + row;
            line.maxY = y + row + 1;
            drawScaled(line, text, x, y, scale, color);
        }
        return argb;
    }

    private static void drawScaled(NucleoPainter target, String text, int x, int y, int scale, int color) {
        NucleoFont.draw(new Scaled(target, x, y, scale), text, 0, 0, color);
    }

    /** Multiplies the coordinates of the font by a whole number, so the little letters get bigger. */
    private static final class Scaled implements NucleoPainter {
        private final NucleoPainter target;
        private final int ox;
        private final int oy;
        private final int scale;

        Scaled(NucleoPainter target, int ox, int oy, int scale) {
            this.target = target;
            this.ox = ox;
            this.oy = oy;
            this.scale = scale;
        }

        @Override
        public void rect(int x1, int y1, int x2, int y2, int argb) {
            target.rect(ox + x1 * scale, oy + y1 * scale, ox + x2 * scale, oy + y2 * scale, argb);
        }

        @Override
        public void text(String text, int x, int y, int argb) {
        }

        @Override
        public int textWidth(String text) {
            return 0;
        }

        @Override
        public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW,
                             int texH) {
            return false;
        }

        @Override
        public int width() {
            return WIDTH;
        }

        @Override
        public int height() {
            return HEIGHT;
        }
    }

    /** A painter that writes into the array of pixels. */
    private static final class Buffer implements NucleoPainter {
        private final int[] argb;
        int minY = 0;
        int maxY = HEIGHT;

        Buffer(int[] argb) {
            this.argb = argb;
        }

        @Override
        public void rect(int x1, int y1, int x2, int y2, int color) {
            for (int y = Math.max(minY, y1); y < Math.min(maxY, y2); y++) {
                for (int x = Math.max(0, x1); x < Math.min(WIDTH, x2); x++) {
                    argb[y * WIDTH + x] = color;
                }
            }
        }

        @Override
        public void text(String text, int x, int y, int color) {
        }

        @Override
        public int textWidth(String text) {
            return 0;
        }

        @Override
        public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW,
                             int texH) {
            return false;
        }

        @Override
        public int width() {
            return WIDTH;
        }

        @Override
        public int height() {
            return HEIGHT;
        }
    }

    private static int mix(int a, int b, double t) {
        int result = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int ca = (a >> shift) & 0xFF;
            int cb = (b >> shift) & 0xFF;
            result |= ((int) Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return result;
    }
}
