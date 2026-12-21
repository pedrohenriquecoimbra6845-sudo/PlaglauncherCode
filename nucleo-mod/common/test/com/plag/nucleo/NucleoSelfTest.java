// Nucleo - a small mod of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Tests that run without the game: what the detection answers for typical launchers, that the panel never draws
 * outside the screen, and (with {@code --png <folder>}) pictures of how the panel looks.
 */
public final class NucleoSelfTest {
    private static int failures;
    private static int checks;

    private static final class Fake implements NucleoDetect.Source {
        final Map<String, String> props = new HashMap<String, String>();
        final Map<String, String> env = new HashMap<String, String>();

        Fake prop(String key, String value) {
            props.put(key, value);
            return this;
        }

        Fake env(String key, String value) {
            env.put(key, value);
            return this;
        }

        @Override
        public String prop(String key) {
            return props.get(key);
        }

        @Override
        public Map<String, String> props() {
            return props;
        }

        @Override
        public Map<String, String> env() {
            return env;
        }
    }

    private static void expect(String name, NucleoResult result, NucleoLauncher launcher, int minConfidence,
                               boolean android) {
        checks++;
        boolean ok = result.launcher == launcher && result.confidence >= minConfidence && result.android == android;
        if (!ok) {
            failures++;
            System.out.println("FAIL " + name + " -> " + result + " (wanted "
                    + (launcher == null ? "?" : launcher.id) + " >= " + minConfidence + " android=" + android + ")");
        } else {
            System.out.println("ok   " + name + " -> " + result);
        }
    }

    private static void ensure(String name, boolean condition) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL " + name);
        } else {
            System.out.println("ok   " + name);
        }
    }

    // ---------------------------------------------------------------- detection

    private static void detection() {
        expect("Plag Launcher says its name",
                NucleoDetect.detect(new Fake().prop("nucleo.launcher", "plag")
                        .prop("minecraft.launcher.brand", "Plag Launcher")),
                NucleoLauncher.PLAG, NucleoResult.SURE, true);
        expect("Tokito Launcher (old name of the Plag Launcher) says its name",
                NucleoDetect.detect(new Fake().prop("nucleo.launcher", "tokito")),
                NucleoLauncher.PLAG, NucleoResult.SURE, true);
        expect("Plag Launcher by brand only",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Plag Launcher")),
                NucleoLauncher.PLAG, NucleoResult.SURE, true);
        expect("Zalith 2 by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "ZalithLauncher")
                        .prop("minecraft.launcher.version", "2.1.0").env("ANDROID_ROOT", "/system")),
                NucleoLauncher.ZALITH2, NucleoResult.LIKELY, true);
        expect("Zalith 1 by version",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "ZalithLauncher")
                        .prop("minecraft.launcher.version", "1.4.0.2").env("ANDROID_ROOT", "/system")),
                NucleoLauncher.ZALITH1, NucleoResult.LIKELY, true);
        expect("Zalith by folder on the SD card",
                NucleoDetect.detect(new Fake().prop("minecraft.client.jar",
                        "/storage/emulated/0/Android/data/com.movtery.zalithlauncher/files/.minecraft/versions/1.21/1.21.jar")),
                NucleoLauncher.ZALITH2, NucleoResult.LIKELY, true);
        expect("Amethyst by app folder",
                NucleoDetect.detect(new Fake().prop("user.home", "/data/user/0/org.angelauramc.amethyst/files")),
                NucleoLauncher.AMETHYST, NucleoResult.LIKELY, true);
        expect("Amethyst by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Amethyst")),
                NucleoLauncher.AMETHYST, NucleoResult.SURE, true);
        expect("FCL by folder",
                NucleoDetect.detect(new Fake().prop("java.home", "/data/user/0/com.tungsten.fcl/files/runtimes/jre17")),
                NucleoLauncher.FCL, NucleoResult.LIKELY, true);
        expect("Mojo by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "MojoLauncher")),
                NucleoLauncher.MOJO, NucleoResult.SURE, true);
        expect("Cryogenic by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Cryogenic Launcher")),
                NucleoLauncher.CRYOGENIC, NucleoResult.SURE, true);
        expect("Cubic by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Cubic Launcher")),
                NucleoLauncher.CUBIC, NucleoResult.SURE, true);
        expect("Amber by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Amber Launcher")),
                NucleoLauncher.AMBER, NucleoResult.SURE, true);
        expect("Thorium by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "ThoriumLauncher")),
                NucleoLauncher.THORIUM, NucleoResult.SURE, true);
        expect("Plag Launcher by folder (typo in the package is real)",
                NucleoDetect.detect(new Fake().prop("user.dir", "/data/user/0/com.tokito.laucher.debug/files")),
                NucleoLauncher.PLAG, NucleoResult.LIKELY, true);
        expect("Pojav-like environment only",
                NucleoDetect.detect(new Fake().env("POJAV_RENDERER", "opengles3")),
                null, NucleoResult.GUESS, true);
        expect("A phone without any hint",
                NucleoDetect.detect(new Fake().env("ANDROID_DATA", "/data")),
                null, NucleoResult.GUESS, true);
        expect("Vanilla launcher by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "minecraft-launcher")),
                NucleoLauncher.VANILLA, NucleoResult.LIKELY, false);
        expect("Vanilla brand copied by TLauncher",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "minecraft-launcher")
                        .prop("java.home", "C:\\Users\\a\\AppData\\Roaming\\.tlauncher\\runtime")),
                NucleoLauncher.TLAUNCHER, NucleoResult.LIKELY, false);
        expect("Lunar Client by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "lunar-client")),
                NucleoLauncher.LUNAR, NucleoResult.SURE, false);
        expect("Badlion by folder",
                NucleoDetect.detect(new Fake().prop("user.dir", "C:\\Users\\a\\AppData\\Roaming\\.minecraft\\Badlion Client")),
                NucleoLauncher.BADLION, NucleoResult.LIKELY, false);
        expect("SKLauncher by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "SKLauncher")),
                NucleoLauncher.SKLAUNCHER, NucleoResult.SURE, false);
        expect("OneClient by folder",
                NucleoDetect.detect(new Fake().prop("user.dir", "/home/me/.local/share/polyfrost/oneclient/instances/x")),
                NucleoLauncher.ONECLIENT, NucleoResult.LIKELY, false);
        expect("Flick Client by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Flick Client")),
                NucleoLauncher.FLICK, NucleoResult.SURE, false);
        expect("Dawn Client by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "DawnClient")),
                NucleoLauncher.DAWN, NucleoResult.SURE, false);
        expect("Horizon Launcher by brand",
                NucleoDetect.detect(new Fake().prop("minecraft.launcher.brand", "Horizon Launcher")),
                NucleoLauncher.HORIZON, NucleoResult.SURE, false);
        expect("CM Client by folder",
                NucleoDetect.detect(new Fake().prop("user.dir", "C:\\Users\\a\\AppData\\Roaming\\CMClient\\1.8")),
                NucleoLauncher.CMCLIENT, NucleoResult.LIKELY, false);
        expect("Modrinth App by folder",
                NucleoDetect.detect(new Fake().prop("java.home",
                        "C:\\Users\\a\\AppData\\Roaming\\ModrinthApp\\meta\\java_versions\\zulu21")),
                NucleoLauncher.MODRINTH, NucleoResult.LIKELY, false);
        expect("CurseForge by folder",
                NucleoDetect.detect(new Fake().prop("user.dir", "C:\\Users\\a\\curseforge\\minecraft\\Instances\\Pack")),
                NucleoLauncher.CURSEFORGE, NucleoResult.LIKELY, false);
        expect("Vanilla by its own Java folder",
                NucleoDetect.detect(new Fake().prop("java.home",
                        "C:\\Users\\a\\AppData\\Roaming\\.minecraft\\runtime\\java-runtime-delta\\windows-x64")),
                NucleoLauncher.VANILLA, NucleoResult.LIKELY, false);
        expect("Nothing at all",
                NucleoDetect.detect(new Fake().prop("os.name", "Linux")),
                null, NucleoResult.UNKNOWN, false);
        ensure("an error never escapes", NucleoDetect.detect(null) != null);
        ensure("byId is case insensitive", NucleoLauncher.byId(" PLAG ") == NucleoLauncher.PLAG);
        ensure("unknown id gives null", NucleoLauncher.byId("nope") == null);
        ensure("real system does not crash", NucleoDetect.detect() != null);
    }

    // ---------------------------------------------------------------- icons, names, banner, loading screen

    /** The pictures that the mod carries (the test runs from the nucleo-mod folder). */
    private static final File RESOURCES = new File(System.getProperty("nucleo.res",
            "common/resources/assets/plag_nucleo"));

    private static void intro() throws java.io.IOException {
        ensure("the intro lasts 4.5 s", NucleoIntro.DURATION_MS == 4500L);
        ensure("the sheet has room for every frame", NucleoIntro.COLS * NucleoIntro.ROWS >= NucleoIntro.FRAMES);
        File sheet = new File(RESOURCES, NucleoIntro.SHEET);
        if (sheet.isFile()) {
            BufferedImage image = ImageIO.read(sheet);
            ensure("the sheet picture has the size that NucleoIntro says (" + image.getWidth() + "x"
                    + image.getHeight() + ")", image.getWidth() == NucleoIntro.SHEET_W
                    && image.getHeight() == NucleoIntro.SHEET_H);
            ensure("the sheet fits in a texture of 2048 pixels (weak graphics chips)", image.getWidth() <= 2048
                    && image.getHeight() <= 2048);
        } else {
            System.out.println("note: no intro sheet at " + sheet + " (skipped)");
        }
        for (NucleoLauncher launcher : NucleoLauncher.values()) {
            File panel = new File(RESOURCES, NucleoIcons.panelPath(launcher.id));
            if (panel.isFile()) {
                BufferedImage image = ImageIO.read(panel);
                ensure("panel picture of " + launcher.id + " is " + NucleoIcons.PANEL_SIZE + "x" + NucleoIcons.PANEL_SIZE,
                        image.getWidth() == NucleoIcons.PANEL_SIZE && image.getHeight() == NucleoIcons.PANEL_SIZE);
            }
        }
        for (String id : NucleoIcons.ids()) {
            File font = new File(RESOURCES, NucleoIcons.fontPath(id));
            File panel = new File(RESOURCES, NucleoIcons.panelPath(id));
            ensure("picture " + id + " has both its sizes or none", font.isFile() == panel.isFile());
        }
    }

    private static void tagsAndClock() {
        int dark = NucleoIcons.tagColor(0xFF2B2B33);
        int r = (dark >> 16) & 0xFF;
        int g = (dark >> 8) & 0xFF;
        int b = dark & 0xFF;
        ensure("the tag of a dark launcher is lightened (" + Integer.toHexString(dark) + ")", r + g + b > 3 * 120);
        ensure("the tag color has no alpha", (dark >>> 24) == 0);
        ensure("a white tag stays white", NucleoIcons.tagColor(0xFFFFFFFF) == 0xFFFFFF);

        Object first = new Object();
        Object second = new Object();
        ensure("the first overlay gets a time", NucleoLoadingClock.elapsed(first, 10_000L) == 0L);
        ensure("a normal frame moves the video by its time", NucleoLoadingClock.elapsed(first, 10_016L) == 16L);
        ensure("a frame that came a second late moves it by two video frames only",
                NucleoLoadingClock.elapsed(first, 11_016L) == 16L + NucleoLoadingClock.MAX_STEP_MS);
        long before = NucleoLoadingClock.elapsed(first, 11_020L);
        ensure("and the video goes on from there", before == 16L + NucleoLoadingClock.MAX_STEP_MS + 4L);
        ensure("a clock that goes back does not rewind the video", NucleoLoadingClock.elapsed(first, 5_000L) == before);
        ensure("another overlay gets no screen", NucleoLoadingClock.elapsed(second) == -1L);
        ensure("nothing is freed while the overlay shows", !NucleoLoadingClock.shouldRelease(true));
        ensure("the sheet is freed once", NucleoLoadingClock.shouldRelease(false));
        ensure("and only once", !NucleoLoadingClock.shouldRelease(false));
        ensure("the screen is over afterwards", NucleoLoadingClock.elapsed(first) == -1L);
    }

    private static void preload() {
        ensure("no wait without the launcher option", NucleoPreload.maxSeconds() == 0);
        NucleoPreload off = new NucleoPreload(0L);
        ensure("a limit of 0 never waits", !off.hold(0L, true, 50, true));

        // the player is not in the world yet: no wait, and the clock does not start
        NucleoPreload early = new NucleoPreload(8000L);
        ensure("no wait before the world exists", !early.hold(0L, false, 0, true));
        ensure("the clock did not start", early.waited(500L) == 0L);

        // chunks arrive for 2 s (one more every tick), then everything is built
        NucleoPreload run = new NucleoPreload(8000L);
        long t = 1000L;
        boolean held = true;
        int chunks = 0;
        long releasedAt = -1L;
        for (int tick = 0; tick < 400 && held; tick++) {
            if (tick < 40) {
                chunks += 4;
            }
            held = run.hold(t, true, chunks, tick >= 40);
            if (!held) {
                releasedAt = t - 1000L;
            }
            t += 50L;
        }
        ensure("it waits while the chunks arrive", releasedAt >= 2000L + NucleoPreload.QUIET_TICKS * 50L - 100L);
        ensure("it is released well before the limit (" + releasedAt + " ms)", releasedAt > 0L && releasedAt < 4000L);
        ensure("it stays released", !run.hold(t, true, chunks + 4, false) && run.released());

        // the game keeps building and never finishes: the limit releases the screen
        NucleoPreload stuck = new NucleoPreload(3000L);
        long end = -1L;
        for (long now = 0L; now < 10000L && end < 0L; now += 50L) {
            if (!stuck.hold(now, true, 100, false)) {
                end = now;
            }
        }
        ensure("the limit releases a screen that never gets ready (" + end + " ms)", end >= 3000L && end <= 3050L);

        // a quiet world still waits the minimum time
        NucleoPreload quick = new NucleoPreload(8000L);
        long first = -1L;
        for (long now = 0L; now < 8000L && first < 0L; now += 50L) {
            if (!quick.hold(now, true, 60, true)) {
                first = now;
            }
        }
        ensure("the minimum time is respected (" + first + " ms)", first >= NucleoPreload.MIN_MS);
        ensure("and a quiet world is released soon after it", first <= NucleoPreload.MIN_MS + 100L);

        // no chunk at all is not "ready" (the server has not sent anything yet)
        NucleoPreload none = new NucleoPreload(2000L);
        boolean heldAll = true;
        for (long now = 0L; now < 1900L; now += 50L) {
            heldAll &= none.hold(now, true, 0, true);
        }
        ensure("it keeps waiting while there is no chunk", heldAll);
    }

    private static void icons() {
        for (NucleoLauncher launcher : NucleoLauncher.values()) {
            ensure("picture id of " + launcher.id, NucleoIcons.glyph(launcher.id) != 0);
            ensure("banner of " + launcher.id + " only uses letters the font has", fontHas(launcher.banner));
        }
        ensure("badge ids exist", NucleoIcons.glyph(NucleoIcons.BADGE_PLAG) != 0
                && NucleoIcons.glyph(NucleoIcons.BADGE_BAW) != 0 && NucleoIcons.glyph(NucleoIcons.BADGE_CREATOR) != 0);
        ensure("glyphs are all different", differentGlyphs());
        ensure("unknown picture has no glyph", NucleoIcons.glyph("nope") == 0);
        for (String nick : NucleoBadges.creatorNicks()) {
            ensure("the creator " + nick + " has a role in both languages",
                    NucleoBadges.role(nick, true) != null && NucleoBadges.role(nick, false) != null);
        }
    }

    private static boolean fontHas(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == ' ' || c == '.' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static boolean differentGlyphs() {
        String[] ids = NucleoIcons.ids();
        for (int i = 0; i < ids.length; i++) {
            for (int j = i + 1; j < ids.length; j++) {
                if (NucleoIcons.glyph(ids[i]) == NucleoIcons.glyph(ids[j])) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void badges() {
        NucleoResult plag = new NucleoResult(NucleoLauncher.PLAG, NucleoResult.SURE, true, null, "test");
        NucleoResult none = new NucleoResult(null, NucleoResult.UNKNOWN, false, null, "test");
        ensure("the owner of the Plag Launcher gets the launcher and the badge",
                NucleoBadges.iconsFor("PedznbPK", "PedznbPK", plag).toString().equals("[plag, badge_plag]"));
        ensure("nicks are not case sensitive",
                NucleoBadges.iconsFor("pedznbpk", "x", plag).toString().equals("[badge_plag]"));
        ensure("BawMC owner badge", NucleoBadges.iconsFor("Excambaw", null, plag).toString().equals("[badge_baw]"));
        ensure("content creator badge",
                NucleoBadges.iconsFor("Dubizao", "other", plag).toString().equals("[badge_creator]"));
        ensure("another player gets nothing", NucleoBadges.iconsFor("Steve", "Alex", plag).isEmpty());
        ensure("yourself gets your launcher", NucleoBadges.iconsFor("Alex", "Alex", plag).toString().equals("[plag]"));
        ensure("an unknown launcher gives no launcher picture", NucleoBadges.iconsFor("Alex", "Alex", none).isEmpty());
        String[] names = {"Alex", "Dubizao"};
        int[] hit = NucleoBadges.findInLine("<Dubizao> oi gente", names);
        ensure("a nick is found in a line of chat", hit != null && hit[0] == 1 && hit[2] == 1);
        ensure("a nick inside a longer word is not found", NucleoBadges.findInLine("xDubizaoz fala", names) == null);
        int[] first = NucleoBadges.findInLine("[VIP] Alex » ola Dubizao", names);
        ensure("the first nick wins", first != null && first[2] == 0);
    }

    private static void banner() {
        ensure("Plag banner when the launcher is unknown",
                "PLAG".equals(NucleoEdition.name(new NucleoResult(null, NucleoResult.UNKNOWN, false, null, "t"))));
        ensure("launcher name on the banner",
                "ZALITH 2".equals(NucleoEdition.name(new NucleoResult(NucleoLauncher.ZALITH2, NucleoResult.SURE, true, null, "t"))));
        ensure("the official launcher keeps the game's own banner",
                NucleoEdition.name(new NucleoResult(NucleoLauncher.VANILLA, NucleoResult.SURE, false, null, "t")) == null);
        for (NucleoLauncher launcher : NucleoLauncher.values()) {
            int[] pixels = NucleoEdition.pixels(launcher.banner);
            int lit = 0;
            for (int pixel : pixels) {
                if ((pixel >>> 24) != 0) {
                    lit++;
                }
            }
            ensure("banner of " + launcher.id + " has the right size and something drawn",
                    pixels.length == NucleoEdition.WIDTH * NucleoEdition.HEIGHT && lit > 150);
            ensure("banner of " + launcher.id + " touches the left and right edge of nothing",
                    edgesClear(pixels));
        }
    }

    private static boolean edgesClear(int[] pixels) {
        for (int y = 0; y < NucleoEdition.HEIGHT; y++) {
            if ((pixels[y * NucleoEdition.WIDTH] >>> 24) != 0
                    || (pixels[y * NucleoEdition.WIDTH + NucleoEdition.WIDTH - 1] >>> 24) != 0) {
                return false;
            }
        }
        return true;
    }

    private static void loading() {
        int[][] sizes = {{427, 240}, {480, 270}, {640, 360}, {320, 100}, {240, 135}, {854, 480}};
        for (int[] size : sizes) {
            for (float alpha : new float[]{1f, 0.5f, 0.01f}) {
                Recorder recorder = new Recorder(size[0], size[1]);
                recorder.pictures = size[0] > 400;
                NucleoLoading.draw(recorder, 1234L, alpha, samples()[0]);
                ensure("loading screen inside " + size[0] + "x" + size[1] + " alpha " + alpha,
                        recorder.outside == 0 && recorder.rects >= 3);
            }
        }
        Recorder late = new Recorder(427, 240);
        NucleoLoading.draw(late, NucleoIntro.DURATION_MS + 3000L, 1f, samples()[0]);
        ensure("after the video only the bar and the text are drawn", late.rects >= 3 && late.icons == 0);
        Recorder gone = new Recorder(427, 240);
        NucleoLoading.draw(gone, 0L, 0f, samples()[0]);
        ensure("a fully faded loading screen draws nothing", gone.rects == 0 && gone.texts == 0);
    }

    // ---------------------------------------------------------------- drawing

    /** Remembers what was drawn, to check it. */
    private static final class Recorder implements NucleoPainter {
        final int width;
        final int height;
        int rects;
        int texts;
        int icons;
        boolean pictures;
        int outside;

        Recorder(int width, int height) {
            this.width = width;
            this.height = height;
        }

        @Override
        public void rect(int x1, int y1, int x2, int y2, int argb) {
            rects++;
            if (x1 < 0 || y1 < 0 || x2 > width || y2 > height || x2 <= x1 || y2 <= y1) {
                outside++;
            }
        }

        @Override
        public void text(String text, int x, int y, int argb) {
            texts++;
            if (x < 0 || y < 0 || x + textWidth(text) > width || y + 8 > height) {
                outside++;
            }
        }

        @Override
        public int textWidth(String text) {
            return text.length() * 6;
        }

        @Override
        public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW,
                             int texH) {
            icons++;
            return pictures;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }
    }

    private static NucleoResult[] samples() {
        return new NucleoResult[]{
                new NucleoResult(NucleoLauncher.PLAG, NucleoResult.SURE, true, null, "test"),
                new NucleoResult(NucleoLauncher.ZALITH2, NucleoResult.LIKELY, true, null, "test"),
                new NucleoResult(NucleoLauncher.FCL, NucleoResult.GUESS, true, null, "test"),
                new NucleoResult(NucleoLauncher.LUNAR, NucleoResult.LIKELY, false, null, "test"),
                new NucleoResult(NucleoLauncher.MODRINTH, NucleoResult.SURE, false, null, "test"),
                new NucleoResult(null, NucleoResult.GUESS, true, "pojav", "test"),
                new NucleoResult(null, NucleoResult.UNKNOWN, false, null, "test")
        };
    }

    private static void drawing() {
        int[][] sizes = {{427, 240}, {480, 270}, {600, 270}, {640, 360}, {400, 180}, {854, 480}, {1920, 1080},
                {300, 150}, {240, 135}, {320, 100}};
        for (int[] size : sizes) {
            for (NucleoResult result : samples()) {
                Recorder recorder = new Recorder(size[0], size[1]);
                NucleoPanel.draw(recorder, 1234L, result);
                ensure("inside the screen " + size[0] + "x" + size[1] + " "
                        + (result.launcher == null ? "?" : result.launcher.id), recorder.outside == 0);
            }
        }
        Recorder big = new Recorder(854, 480);
        NucleoPanel.draw(big, 0L, samples()[0]);
        ensure("big screen draws logo, badges and texts", big.rects > 150 && big.texts >= 5);
        Recorder tiny = new Recorder(200, 100);
        NucleoPanel.draw(tiny, 0L, samples()[0]);
        ensure("too small a screen draws nothing", tiny.rects == 0 && tiny.texts == 0);
    }

    // ---------------------------------------------------------------- pictures

    /** Draws into an image, with the width of the text measured by a plain font. */
    private static final class ImagePainter implements NucleoPainter {
        final BufferedImage image;
        final Graphics2D g;
        final int width;
        final int height;

        ImagePainter(int width, int height) {
            this.width = width;
            this.height = height;
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
        }

        void background() {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int r = 40 + (x * 40) / width;
                    int gg = 70 + (y * 60) / height;
                    int b = 40 + ((x + y) % 7 == 0 ? 8 : 0);
                    image.setRGB(x, y, 0xFF000000 | (r << 16) | (gg << 8) | b);
                }
            }
            // the 200 pixel wide buttons of the title screen
            g.setColor(new Color(0xB0606060, true));
            for (int i = 0; i < 4; i++) {
                g.fillRect(width / 2 - 100, height / 2 - 20 + i * 24, 200, 20);
            }
        }

        @Override
        public void rect(int x1, int y1, int x2, int y2, int argb) {
            int alpha = (argb >>> 24) & 0xFF;
            for (int y = Math.max(0, y1); y < Math.min(height, y2); y++) {
                for (int x = Math.max(0, x1); x < Math.min(width, x2); x++) {
                    int under = image.getRGB(x, y);
                    int out = 0xFF000000;
                    for (int shift = 16; shift >= 0; shift -= 8) {
                        int a = (under >> shift) & 0xFF;
                        int b = (argb >> shift) & 0xFF;
                        out |= ((a * (255 - alpha) + b * alpha) / 255 & 0xFF) << shift;
                    }
                    image.setRGB(x, y, out);
                }
            }
        }

        @Override
        public void text(String text, int x, int y, int argb) {
            g.setColor(new Color(0xFF3F3F3F));
            g.drawString(text, x + 1, y + 8);
            g.setColor(new Color(argb, true));
            g.drawString(text, x, y + 7);
        }

        @Override
        public int textWidth(String text) {
            return g.getFontMetrics().stringWidth(text);
        }

        @Override
        public boolean image(String path, int x, int y, int w, int h, int u, int v, int srcW, int srcH, int texW,
                             int texH) {
            File file = new File(RESOURCES, path);
            if (!file.isFile()) {
                return false;
            }
            try {
                BufferedImage picture = ImageIO.read(file);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(picture, x, y, x + w, y + h, u, v, u + srcW, v + srcH, null);
                return true;
            } catch (java.io.IOException e) {
                return false;
            }
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }
    }

    private static void pictures(File folder) throws Exception {
        folder.mkdirs();
        NucleoResult[] results = samples();
        int[][] sizes = {{427, 240}, {427, 140}, {400, 180}, {480, 130}};
        List<String> done = new ArrayList<String>();
        for (int[] size : sizes) {
            for (int i = 0; i < results.length; i += 3) {
                ImagePainter painter = new ImagePainter(size[0], size[1]);
                painter.background();
                NucleoPanel.draw(painter, 0L, results[i]);
                int zoom = 3;
                BufferedImage big = new BufferedImage(size[0] * zoom, size[1] * zoom, BufferedImage.TYPE_INT_RGB);
                Graphics2D bg = big.createGraphics();
                bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                bg.drawImage(painter.image, 0, 0, size[0] * zoom, size[1] * zoom, null);
                bg.dispose();
                String name = "panel_" + size[0] + "x" + size[1] + "_"
                        + (results[i].launcher == null ? "unknown" : results[i].launcher.id) + ".png";
                ImageIO.write(big, "png", new File(folder, name));
                done.add(name);
            }
        }
        // the banner under the logo, on a dark blue like the game's panorama
        String[] banners = {"PLAG", "ZALITH 2", "CRYOGENIC", "CURSEFORGE", "CM 1.8"};
        BufferedImage strip = new BufferedImage(NucleoEdition.WIDTH * 2, NucleoEdition.HEIGHT * 2 * banners.length / 1,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = strip.createGraphics();
        sg.setColor(new Color(0xFF28324A));
        sg.fillRect(0, 0, strip.getWidth(), strip.getHeight());
        for (int i = 0; i < banners.length; i++) {
            int[] pixels = NucleoEdition.pixels(banners[i]);
            BufferedImage one = new BufferedImage(NucleoEdition.WIDTH, NucleoEdition.HEIGHT, BufferedImage.TYPE_INT_ARGB);
            one.setRGB(0, 0, NucleoEdition.WIDTH, NucleoEdition.HEIGHT, pixels, 0, NucleoEdition.WIDTH);
            sg.drawImage(one, 0, i * NucleoEdition.HEIGHT * 2, NucleoEdition.WIDTH * 2, NucleoEdition.HEIGHT * 2, null);
        }
        sg.dispose();
        ImageIO.write(strip, "png", new File(folder, "banners.png"));
        done.add("banners.png");
        // the loading screen, in the middle and at the end of the fade
        int[][] loadingSizes = {{427, 240}, {320, 150}};
        long[] times = {0L, 700L, 1500L, 2600L, 4400L, 6000L};
        for (int[] size : loadingSizes) {
            for (long time : times) {
                float alpha = 1f;
                ImagePainter painter = new ImagePainter(size[0], size[1]);
                painter.background();
                NucleoLoading.draw(painter, time, alpha, results[1]);
                int zoom = 2;
                BufferedImage big = new BufferedImage(size[0] * zoom, size[1] * zoom, BufferedImage.TYPE_INT_RGB);
                Graphics2D bg = big.createGraphics();
                bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                bg.drawImage(painter.image, 0, 0, size[0] * zoom, size[1] * zoom, null);
                bg.dispose();
                String name = "loading_" + size[0] + "x" + size[1] + "_" + time + ".png";
                ImageIO.write(big, "png", new File(folder, name));
                done.add(name);
            }
        }
        System.out.println("pictures: " + done);
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        detection();
        intro();
        icons();
        badges();
        tagsAndClock();
        preload();
        banner();
        loading();
        drawing();
        for (int i = 0; i + 1 < args.length; i++) {
            if ("--png".equals(args[i])) {
                pictures(new File(args[i + 1]));
            }
        }
        System.out.println(checks + " checks, " + failures + " failures");
        if (failures > 0) {
            System.exit(1);
        }
    }
}
