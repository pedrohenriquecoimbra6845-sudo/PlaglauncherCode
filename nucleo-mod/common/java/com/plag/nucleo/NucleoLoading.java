// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * The loading screen of the Plag Launcher, drawn over the red Mojang screen while the game starts: the intro video
 * of the Plag Launcher (see {@link NucleoIntro}) and a bar that keeps moving until the game is ready. It only uses
 * {@link NucleoPainter}.
 */
public final class NucleoLoading {
    private NucleoLoading() {
    }

    private static final int BLACK = 0xFF000000;
    private static final int BACKGROUND = 0xFF0C0C11;
    private static final int GLOW = 0xFF1A1A24;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int DIM = 0xFF9A9AA6;
    private static final int ACCENT = 0xFFFFC857;

    /** True when this screen should replace the Mojang one (not with {@code -Dnucleo.loading=false}). */
    public static boolean enabled() {
        return !"false".equals(System.getProperty("nucleo.loading")) && !"true".equals(System.getProperty("nucleo.hide"));
    }

    /**
     * Draws the screen over the whole window.
     *
     * <p>First the intro video of the Plag Launcher plays (black screen, white letters). After it ends, and while the
     * game is still loading, a small bar keeps moving. If the picture sheet of the video is not in the mod, the
     * Plag logo with its name is shown instead.
     *
     * @param elapsedMs how long the screen has been showing (moves the video, the bar and the glow)
     * @param alpha     1 = fully visible, 0 = gone (used for the fade at the end)
     */
    public static void draw(NucleoPainter target, long elapsedMs, float alpha, NucleoResult result) {
        if (alpha <= 0f) {
            return;
        }
        boolean pt = NucleoText.portuguese();
        NucleoPainter p = alpha >= 0.999f ? target : new Faded(target, alpha);
        int w = target.width();
        int h = target.height();
        int cx = w / 2;

        p.rect(0, 0, w, h, BLACK);
        boolean video = elapsedMs < NucleoIntro.DURATION_MS;
        boolean played = video && alpha >= 0.999f && NucleoIntro.draw(target, elapsedMs);
        if (!video) {
            // the video is over: the screen stays black until the game is ready
            elapsedMs -= NucleoIntro.DURATION_MS;
        } else if (!played && alpha >= 0.999f) {
            fallback(p, target, elapsedMs, result, pt);
            return;
        }

        // the bar at the bottom: a short piece that goes back and forth
        int barW = Math.min(140, Math.max(60, w / 3));
        int bx = cx - barW / 2;
        int by = h - 26;
        p.rect(bx, by, bx + barW, by + 2, 0xFF1C1C22);
        int piece = barW / 3;
        double t = (elapsedMs % 1600L) / 800.0;
        double eased = t <= 1.0 ? t : 2.0 - t;
        eased = eased * eased * (3.0 - 2.0 * eased);
        int px = bx + (int) Math.round((barW - piece) * eased);
        p.rect(px, by, px + piece, by + 2, WHITE);
        if (!video) {
            centered(p, NucleoText.loading(pt) + dots(elapsedMs), cx, by + 8, DIM);
        }
    }

    /** The screen without the video: the Plag logo, the name, a bar and the launcher in use. */
    private static void fallback(NucleoPainter p, NucleoPainter target, long elapsedMs, NucleoResult result,
                                 boolean pt) {
        int w = target.width();
        int h = target.height();
        int cx = w / 2;
        p.rect(0, 0, w, h, BACKGROUND);
        int bandTop = h / 2 - Math.max(40, h / 5);
        p.rect(0, bandTop, w, h / 2 + Math.max(40, h / 5), GLOW);

        int scale = h >= 240 ? 4 : h >= 150 ? 3 : 2;
        int size = 16 * scale;
        int ly = h / 2 - size / 2 - 14;
        double pulse = 0.5 + 0.5 * Math.sin(elapsedMs / 450.0);
        int ring = mix(0xFF3A3A44, ACCENT, pulse);
        NucleoLogo.draw(p, cx - size / 2, ly, scale, NucleoLogo.christmas(), ring);

        int ty = ly + size + 8;
        centered(p, "PLAG LAUNCHER", cx, ty, WHITE);
        centered(p, NucleoText.loading(pt) + dots(elapsedMs), cx, ty + 12, DIM);

        int barW = Math.min(140, Math.max(60, w / 3));
        int bx = cx - barW / 2;
        int by = ty + 28;
        p.rect(bx, by, bx + barW, by + 3, 0xFF2A2A33);
        int piece = barW / 3;
        double t = (elapsedMs % 1600L) / 800.0;
        double eased = t <= 1.0 ? t : 2.0 - t;
        eased = eased * eased * (3.0 - 2.0 * eased);
        int px = bx + (int) Math.round((barW - piece) * eased);
        p.rect(px, by, px + piece, by + 3, ACCENT);

        if (result != null && result.launcher != null) {
            String text = NucleoText.inUse(pt) + " " + NucleoText.name(result, pt);
            int tw = target.textWidth(text);
            int iconSize = 12;
            int fx = cx - (tw + iconSize + 4) / 2;
            int fy = h - 22;
            boolean drawn = target.icon(result.launcher.id, fx, fy - 2, iconSize);
            p.text(text, fx + (drawn ? iconSize + 4 : 0), fy, DIM);
        }
    }

    private static String dots(long elapsedMs) {
        int count = (int) ((elapsedMs / 400L) % 4L);
        return count == 0 ? "" : count == 1 ? "." : count == 2 ? ".." : "...";
    }

    private static void centered(NucleoPainter p, String text, int cx, int y, int argb) {
        p.text(text, cx - p.textWidth(text) / 2, y, argb);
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

    /** Makes everything that is drawn a little see-through (the fade out). Pictures are not drawn while fading. */
    private static final class Faded implements NucleoPainter {
        private final NucleoPainter target;
        private final float alpha;

        Faded(NucleoPainter target, float alpha) {
            this.target = target;
            this.alpha = alpha;
        }

        private int fade(int argb) {
            int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
            return (a << 24) | (argb & 0xFFFFFF);
        }

        @Override
        public void rect(int x1, int y1, int x2, int y2, int argb) {
            target.rect(x1, y1, x2, y2, fade(argb));
        }

        @Override
        public void text(String text, int x, int y, int argb) {
            int faded = fade(argb);
            // the game draws text with a nearly empty alpha as fully visible, so leave it out instead
            if ((faded >>> 24) >= 8) {
                target.text(text, x, y, faded);
            }
        }

        @Override
        public int textWidth(String text) {
            return target.textWidth(text);
        }

        @Override
        public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW,
                             int texH) {
            return false;
        }

        @Override
        public int width() {
            return target.width();
        }

        @Override
        public int height() {
            return target.height();
        }
    }
}
