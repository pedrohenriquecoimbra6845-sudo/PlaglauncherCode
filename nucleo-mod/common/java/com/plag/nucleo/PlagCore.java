// Plag Client - part of the Plag Launcher project (GPL-3.0, see the LICENSE file of the repository).
package com.plag.nucleo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** Settings, menu, HUD and crosshair of the client. Plain Java: the game part only feeds and draws it. */
public final class PlagCore {
	/** GLFW codes of the two keys that can open the menu */
	public static final int KEY_LSHIFT = 340;
	public static final int KEY_RSHIFT = 344;

	private static final String[] TABS = {"Mods", "Jogo", "Mira", "Config"};
	private static final String[] CORNERS = {"Cima esq.", "Cima dir.", "Baixo esq.", "Baixo dir."};
	private static final String[] COLOR_NAMES = {"Branco", "Verde", "Ciano", "Vermelho", "Amarelo", "Roxo"};
	private static final int[] COLORS = {0xFFFFFFFF, 0xFF55FF55, 0xFF33E6FF, 0xFFFF5555, 0xFFFFE055, 0xFFC77DFF};
	private static final String[] SHAPES = {"Padrão", "Cruz", "Ponto", "Círculo", "X"};
	private static final String[] SIZES = {"4", "2", "3", "6", "8", "10"};
	private static final String[] THICK = {"1", "2", "3"};
	private static final String[] GAPS = {"2", "4", "6", "0", "1"};
	private static final String[] KEYS = {"LShift", "RShift"};

	private static final int ROW = 18;
	private static final int TOP = 38;

	/** What the game part reads for the HUD */
	public static final class Data {
		public int fps;
		public int ping = -1;
		public int totems;
		public long ramUsedMb;
		public long ramMaxMb;
	}

	/** One line of the menu: a switch (values null, info null), a list of values, or only a text */
	private static final class Item {
		final String key;
		final String label;
		final String[] values;
		final String info;

		Item(String key, String label, String[] values, String info) {
			this.key = key;
			this.label = label;
			this.values = values;
			this.info = info;
		}
	}

	private final Properties props = new Properties();
	private final File file;
	private int tab;

	private final ArrayDeque<Long> left = new ArrayDeque<Long>();
	private final ArrayDeque<Long> right = new ArrayDeque<Long>();
	private boolean wasLeft;
	private boolean wasRight;
	private int combo;
	private long lastHit;
	private long lastTimePacket;
	private double tps = -1;

	public PlagCore(File file) {
		this.file = file;
		if (file.isFile()) {
			try (InputStream in = new FileInputStream(file)) {
				props.load(in);
			} catch (Exception e) {
				System.err.println("[Nucleo] could not read the client settings: " + e);
			}
		}
	}

	// ------------------------------------------------------------------ settings

	public boolean on(String key) {
		boolean def = key.equals("hud.fps") || key.equals("hud.scoreboard") || key.equals("hud.hotbar")
				|| key.equals("hud.bg") || key.equals("game.bob");
		return Boolean.parseBoolean(props.getProperty(key, String.valueOf(def)));
	}

	private int index(String key, int count) {
		try {
			int value = Integer.parseInt(props.getProperty(key, "0"));
			return value >= 0 && value < count ? value : 0;
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public String get(String key) {
		return props.getProperty(key);
	}

	public void set(String key, String value) {
		if (value == null) {
			props.remove(key);
		} else {
			props.setProperty(key, value);
		}
		try {
			File dir = file.getParentFile();
			if (dir != null) {
				dir.mkdirs();
			}
			try (OutputStream out = new FileOutputStream(file)) {
				props.store(out, "Plag Client");
			}
		} catch (Exception e) {
			System.err.println("[Nucleo] could not save the client settings: " + e);
		}
	}

	public int menuKey() {
		return index("menu.key", KEYS.length) == 1 ? KEY_RSHIFT : KEY_LSHIFT;
	}

	// ------------------------------------------------------------------ counters

	public void mouse(boolean leftDown, boolean rightDown, long now) {
		if (leftDown && !wasLeft) {
			left.add(now);
		}
		if (rightDown && !wasRight) {
			right.add(now);
		}
		wasLeft = leftDown;
		wasRight = rightDown;
		trim(left, now);
		trim(right, now);
	}

	private static void trim(ArrayDeque<Long> clicks, long now) {
		while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) {
			clicks.removeFirst();
		}
	}

	public void attack(long now) {
		//the game can report the same hit more than once in the same instant
		if (now - lastHit < 40L) {
			return;
		}
		combo = now - lastHit > 3000L ? 1 : combo + 1;
		lastHit = now;
	}

	public void hurt() {
		combo = 0;
	}

	/** The server sends its time every 20 ticks: the space between two of them says how fast it runs */
	public void serverTime(long now) {
		long passed = now - lastTimePacket;
		if (lastTimePacket > 0 && passed < 100L) {
			return;
		}
		if (lastTimePacket > 0 && passed < 10000L) {
			double value = Math.min(20.0, 20000.0 / passed);
			tps = tps < 0 ? value : tps * 0.7 + value * 0.3;
		}
		lastTimePacket = now;
	}

	public void leftWorld() {
		lastTimePacket = 0;
		tps = -1;
		combo = 0;
	}

	// ------------------------------------------------------------------ HUD

	public void drawHud(NucleoPainter p, Data data, long now) {
		List<String> lines = new ArrayList<String>();
		if (on("hud.fps")) {
			lines.add("FPS: " + data.fps);
		}
		if (on("hud.cps")) {
			lines.add("CPS: " + left.size() + " | " + right.size());
		}
		if (on("hud.ram")) {
			lines.add("RAM: " + data.ramUsedMb + "/" + data.ramMaxMb + " MB");
		}
		if (on("hud.combo")) {
			lines.add("Combo: " + (now - lastHit > 3000L ? 0 : combo));
		}
		if (on("hud.tps")) {
			lines.add("TPS: " + (tps < 0 ? "--" : String.format(Locale.US, "%.1f", tps)));
		}
		if (on("hud.ping")) {
			lines.add("Ping: " + (data.ping < 0 ? "--" : data.ping + " ms"));
		}
		if (on("hud.time")) {
			lines.add(new SimpleDateFormat("HH:mm:ss").format(new Date()));
		}
		if (on("hud.totem")) {
			lines.add("Totens: " + data.totems);
		}
		int corner = index("hud.corner", CORNERS.length);
		int color = COLORS[index("hud.color", COLORS.length)];
		boolean atRight = corner == 1 || corner == 3;
		int y = corner >= 2 ? p.height() - 44 - lines.size() * 12 : 4;
		for (String line : lines) {
			int w = p.textWidth(line) + 8;
			int x = atRight ? p.width() - w - 4 : 4;
			if (on("hud.bg")) {
				p.rect(x, y, x + w, y + 11, 0x90000000);
			}
			p.text(line, x + 4, y + 2, color);
			y += 12;
		}
	}

	// ------------------------------------------------------------------ crosshair

	public boolean customCrosshair() {
		return index("cross.shape", SHAPES.length) != 0;
	}

	public void drawCrosshair(NucleoPainter p) {
		int shape = index("cross.shape", SHAPES.length);
		int color = COLORS[index("cross.color", COLORS.length)];
		int size = Integer.parseInt(SIZES[index("cross.size", SIZES.length)]);
		int thick = Integer.parseInt(THICK[index("cross.thick", THICK.length)]);
		int gap = Integer.parseInt(GAPS[index("cross.gap", GAPS.length)]);
		int cx = p.width() / 2;
		int cy = p.height() / 2;
		int half = thick / 2;
		if (shape == 1) {
			p.rect(cx - gap - size, cy - half, cx - gap, cy - half + thick, color);
			p.rect(cx + gap + 1, cy - half, cx + gap + 1 + size, cy - half + thick, color);
			p.rect(cx - half, cy - gap - size, cx - half + thick, cy - gap, color);
			p.rect(cx - half, cy + gap + 1, cx - half + thick, cy + gap + 1 + size, color);
		} else if (shape == 2) {
			p.rect(cx - thick, cy - thick, cx + thick, cy + thick, color);
		} else if (shape == 3) {
			double radius = size + gap;
			for (int degree = 0; degree < 360; degree += 10) {
				int x = cx + (int) Math.round(Math.cos(Math.toRadians(degree)) * radius);
				int y = cy + (int) Math.round(Math.sin(Math.toRadians(degree)) * radius);
				p.rect(x, y, x + thick, y + thick, color);
			}
		} else if (shape == 4) {
			for (int i = gap + 1; i <= gap + size; i++) {
				p.rect(cx - i, cy - i, cx - i + thick, cy - i + thick, color);
				p.rect(cx + i, cy - i, cx + i + thick, cy - i + thick, color);
				p.rect(cx - i, cy + i, cx - i + thick, cy + i + thick, color);
				p.rect(cx + i, cy + i, cx + i + thick, cy + i + thick, color);
			}
		}
	}

	// ------------------------------------------------------------------ menu

	private List<Item> items() {
		List<Item> list = new ArrayList<Item>();
		if (tab == 0) {
			String[] keys = {"fps", "cps", "ram", "combo", "tps", "ping", "time", "totem", "scoreboard", "hotbar"};
			String[] labels = {"FPS", "CPS", "RAM", "Combo", "TPS", "Ping", "Hora real", "Totens", "Scoreboard", "Hotbar"};
			for (int i = 0; i < keys.length; i++) {
				list.add(new Item("hud." + keys[i], labels[i], null, null));
			}
		} else if (tab == 1) {
			list.add(new Item("game.sprint", "Sprint sempre", null, null));
			list.add(new Item("game.bright", "Full Bright", null, null));
			list.add(new Item("game.bob", "Balanço da visão", null, null));
			list.add(new Item("game.fpsboost", "FPS Boost", null, null));
			list.add(new Item("game.cullbiome", "Culling biomas", null, null));
			list.add(new Item("game.cullcave", "Culling cavernas", null, null));
		} else if (tab == 2) {
			list.add(new Item("cross.shape", "Mira", SHAPES, null));
			list.add(new Item("cross.color", "Cor", COLOR_NAMES, null));
			list.add(new Item("cross.size", "Tamanho", SIZES, null));
			list.add(new Item("cross.thick", "Espessura", THICK, null));
			list.add(new Item("cross.gap", "Abertura", GAPS, null));
		} else {
			list.add(new Item("hud.corner", "HUD", CORNERS, null));
			list.add(new Item("hud.color", "Cor HUD", COLOR_NAMES, null));
			list.add(new Item("hud.bg", "Fundo HUD", null, null));
			list.add(new Item("menu.key", "Tecla", KEYS, null));
			String fix = System.getProperty("nucleo.preload") != null ? "ligado" : "no Launcher";
			list.add(new Item("", "MobileGlues Fix", null, fix));
			list.add(new Item("", "FPS Estável", null, "no Launcher"));
			list.add(new Item("", "Travadas", null, "no Launcher"));
		}
		return list;
	}

	private static int panelWidth(int width) {
		return Math.min(300, width - 16);
	}

	private static int panelHeight() {
		return TOP + 5 * ROW + 6;
	}

	public void drawMenu(NucleoPainter p, int mouseX, int mouseY) {
		int w = panelWidth(p.width());
		int h = panelHeight();
		int x = (p.width() - w) / 2;
		int y = (p.height() - h) / 2;
		p.rect(x - 1, y - 1, x + w + 1, y + h + 1, 0x90FFFFFF);
		p.rect(x, y, x + w, y + h, 0xF0101014);
		p.text("PLAG CLIENT", x + 8, y + 6, 0xFFFFFFFF);
		int tabW = (w - 8) / TABS.length;
		for (int i = 0; i < TABS.length; i++) {
			int tx = x + 4 + i * tabW;
			p.rect(tx + 1, y + 18, tx + tabW - 1, y + 33, i == tab ? 0xFFEDEDED : 0x30FFFFFF);
			p.text(TABS[i], tx + (tabW - p.textWidth(TABS[i])) / 2, y + 22, i == tab ? 0xFF101014 : 0xFFFFFFFF);
		}
		List<Item> list = items();
		int cellW = (w - 8) / 2;
		for (int i = 0; i < list.size(); i++) {
			Item item = list.get(i);
			int cx = x + 4 + (i % 2) * cellW;
			int cy = y + TOP + (i / 2) * ROW;
			boolean hover = mouseX >= cx && mouseX < cx + cellW && mouseY >= cy && mouseY < cy + ROW;
			p.rect(cx + 1, cy + 1, cx + cellW - 1, cy + ROW - 1, hover ? 0x50FFFFFF : 0x28FFFFFF);
			String value;
			int color = 0xFFCFCFCF;
			if (item.info != null) {
				value = item.info;
				color = 0xFF8A8A8A;
			} else if (item.values != null) {
				value = item.values[index(item.key, item.values.length)];
			} else {
				boolean enabled = on(item.key);
				value = enabled ? "ON" : "OFF";
				color = enabled ? 0xFF55FF55 : 0xFF8A8A8A;
			}
			p.text(item.label, cx + 5, cy + 5, 0xFFFFFFFF);
			p.text(value, cx + cellW - 5 - p.textWidth(value), cy + 5, color);
		}
	}

	public boolean clickMenu(int mouseX, int mouseY, int width, int height) {
		int w = panelWidth(width);
		int x = (width - w) / 2;
		int y = (height - panelHeight()) / 2;
		int tabW = (w - 8) / TABS.length;
		if (mouseY >= y + 18 && mouseY < y + 33) {
			for (int i = 0; i < TABS.length; i++) {
				if (mouseX >= x + 4 + i * tabW && mouseX < x + 4 + (i + 1) * tabW) {
					tab = i;
					return true;
				}
			}
		}
		List<Item> list = items();
		int cellW = (w - 8) / 2;
		for (int i = 0; i < list.size(); i++) {
			Item item = list.get(i);
			int cx = x + 4 + (i % 2) * cellW;
			int cy = y + TOP + (i / 2) * ROW;
			if (item.info == null && mouseX >= cx && mouseX < cx + cellW && mouseY >= cy && mouseY < cy + ROW) {
				if (item.values != null) {
					set(item.key, String.valueOf((index(item.key, item.values.length) + 1) % item.values.length));
				} else {
					set(item.key, String.valueOf(!on(item.key)));
				}
				return true;
			}
		}
		return false;
	}
}
