// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

/**
 * The intro video of the Plag Launcher ("PLAG LAUNCHER STUDIOS"), as a picture sheet.
 *
 * <p>The game cannot play a video, so the frames of the video are in one picture (a grid) and the loading screen
 * shows one frame after the other. The sheet is made by {@code nucleo-mod/tools/make_intro.py} from the video in
 * {@code nucleo-mod/common/intro}; the numbers here must be the same as in that script. There is no sound.
 */
public final class NucleoIntro {
    private NucleoIntro() {
    }

    public static final String SHEET = "textures/intro/sheet.png";
    public static final int FPS = 20;
    public static final int FRAMES = 90;
    public static final int COLS = 6;
    public static final int FRAME_W = 480;
    public static final int FRAME_H = 80;
    public static final int ROWS = (FRAMES + COLS - 1) / COLS;
    public static final int SHEET_W = COLS * FRAME_W;
    public static final int SHEET_H = ROWS * FRAME_H;

    /** How long the video lasts. */
    public static final long DURATION_MS = FRAMES * 1000L / FPS;

    /**
     * Draws the frame of the video that belongs to the time {@code elapsedMs}, in the middle of the screen. Returns
     * false when the picture sheet is not in the mod (the loading screen then draws its own logo).
     */
    public static boolean draw(NucleoPainter p, long elapsedMs) {
        int frame = (int) Math.max(0L, Math.min(FRAMES - 1L, elapsedMs * FPS / 1000L));
        int w = Math.min(Math.round(p.width() * 0.8f), FRAME_W * 2);
        int h = Math.round(w * (float) FRAME_H / FRAME_W);
        int x = (p.width() - w) / 2;
        int y = (p.height() - h) / 2;
        return p.image(SHEET, x, y, w, h, (frame % COLS) * FRAME_W, (frame / COLS) * FRAME_H, FRAME_W, FRAME_H,
                SHEET_W, SHEET_H);
    }
}
