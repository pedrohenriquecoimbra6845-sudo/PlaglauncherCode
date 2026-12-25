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

/** Settings, menu, HUD editor and crosshair of the client. Plain Java: the game part only feeds and draws it. */
public final class PlagCore {
	/** GLFW codes of the two keys that can open the menu */
	public static final int KEY_LSHIFT = 340;
	public static final int KEY_RSHIFT = 344;
	/** What a click did */
	public static final int NOTHING = 0;
	public static final int HANDLED = 1;
	public static final int CLOSE = 2;

	/** Files shared with the launcher (see PlagBridge in the launcher) */
	private static final String REQUEST = "plag_bridge_request.txt";
	private static final String STATUS = "plag_bridge_status.txt";

	private static final String[] TABS = {"Mods", "Jogo", "Mira", "Desempenho", "Config"};
	private static final String[] HUD = {"fps", "cps", "ram", "combo", "tps", "ping", "time", "totem"};
	private static final String[] HUD_NAMES = {"FPS", "CPS", "RAM", "Combo", "TPS", "Ping", "Hora real", "Totens"};
	private static final String[] COLOR_NAMES = {"Branco", "Verde", "Ciano", "Vermelho", "Amarelo", "Roxo"};
	private static final int[] COLORS = {0xFFFFFFFF, 0xFF55FF55, 0xFF33E6FF, 0xFFFF5555, 0xFFFFE055, 0xFFC77DFF};
	private static final String[] SHAPES = {"Padrão", "Cruz", "Ponto", "Círculo", "X"};
	private static final String[] SIZES = {"4", "2", "3", "6", "8", "10"};
	private static final String[] THICK = {"1", "2", "3"};
	private static final String[] GAPS = {"2", "4", "6", "0", "1"};
	private static final String[] KEYS = {"LShift", "RShift"};
	private static final String[] THEME_NAMES = {"Launcher", "Liquid Glass", "Transparente", "Neon", "Minecraft", "PlagPunk"};
	private static final String[] THEME_IDS = {"", "LIQUID_GLASS", "TRANSPARENT", "NEON", "MINECRAFT", "PLAGPUNK"};

	/** What the game part reads for the HUD */
	public static final class Data {
		public int fps;
		public int ping = -1;
		public int totems;
		public long ramUsedMb;
		public long ramMaxMb;
	}

	/** Colors of one launcher theme */
	private static final class Theme {
		final int panel;
		final int side;
		final int card;
		final int accent;
		final int onAccent;
		final int border;
		final boolean bevel;

		Theme(int panel, int side, int card, int accent, int onAccent, int border, boolean bevel) {
			this.panel = panel;
			this.side = side;
			this.card = card;
			this.accent = accent;
			this.onAccent = onAccent;
			this.border = border;
			this.bevel = bevel;
		}
	}

	private static final int TOGGLE = 0;
	private static final int CYCLE = 1;
	private static final int STABLE = 2;
	private static final int RECORD = 3;
	private static final int INFO = 4;

	/** One card of the menu */
	private static final class Card {
		final int kind;
		final String key;
		final String label;
		final String[] values;
		int x;
		int y;
		int w;

		Card(int kind, String key, String label, String[] values) {
			this.kind = kind;
			this.key = key;
			this.label = label;
			this.values = values;
		}
	}

	private final Properties props = new Properties();
	private final Properties status = new Properties();
	private final File file;
	private final File gameDir;
	private long lastPoll;
	private int tab;

	private boolean editing;
	private String dragging;
	private int grabX;
	private int grabY;
	private int dragX;
	private int dragY;
	private Data last = new Data();

	private final ArrayDeque<Long> left = new ArrayDeque<Long>();
	private final ArrayDeque<Long> right = new ArrayDeque<Long>();
	private boolean wasLeft;
	private boolean wasRight;
	private int combo;
	private long lastHit;
	private long lastTimePacket;
	private double tps = -1;

	public PlagCore(File file, File gameDir) {
		this.file = file;
		this.gameDir = gameDir;
		load(props, file);
	}

	private static void load(Properties into, File from) {
		if (from.isFile()) {
			try (InputStream in = new FileInputStream(from)) {
				into.load(in);
			} catch (Exception e) {
				System.err.println("[Nucleo] could not read " + from.getName() + ": " + e);
			}
		}
	}

	// ------------------------------------------------------------------ settings and launcher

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

	/** Reads once a second what the launcher says (theme, stable FPS, recording) */
	public void poll(long now) {
		if (now - lastPoll >= 1000L) {
			lastPoll = now;
			status.clear();
			load(status, new File(gameDir, STATUS));
		}
	}

	private void request(String line) {
		try (OutputStream out = new FileOutputStream(new File(gameDir, REQUEST), true)) {
			out.write((line + "\n").getBytes("UTF-8"));
		} catch (Exception e) {
			System.err.println("[Nucleo] could not talk to the launcher: " + e);
		}
	}

	private Theme theme() {
		String id = THEME_IDS[index("theme", THEME_IDS.length)];
		if (id.isEmpty()) {
			id = status.getProperty("theme", "LIQUID_GLASS");
		}
		if (id.equals("TRANSPARENT")) {
			return new Theme(0x98000000, 0x30FFFFFF, 0x28FFFFFF, 0xFFE88AC8, 0xFF200818, 0x50FFFFFF, false);
		}
		if (id.equals("NEON")) {
			return new Theme(0xF00A0814, 0xFF110E20, 0xFF1E1936, 0xFF00F0FF, 0xFF00252A, 0xFFFF2BD6, false);
		}
		if (id.equals("MINECRAFT")) {
			return new Theme(0xF8272727, 0xFF1F1F1F, 0xFF4A4A4A, 0xFF7CB342, 0xFF10240A, 0xFF000000, true);
		}
		if (id.equals("PLAGPUNK")) {
			return new Theme(0xF4120A1E, 0xFF1B0F2E, 0xFF281743, 0xFFFF2BD6, 0xFF2A0024, 0xFF00F0FF, false);
		}
		return new Theme(0xE816181D, 0x26FFFFFF, 0x30FFFFFF, 0xFFEDEDED, 0xFF101014, 0x90FFFFFF, false);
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

	private String hudText(int element, long now) {
		if (element == 0) {
			return "FPS: " + last.fps;
		}
		if (element == 1) {
			return "CPS: " + left.size() + " | " + right.size();
		}
		if (element == 2) {
			return "RAM: " + last.ramUsedMb + "/" + last.ramMaxMb + " MB";
		}
		if (element == 3) {
			return "Combo: " + (now - lastHit > 3000L ? 0 : combo);
		}
		if (element == 4) {
			return "TPS: " + (tps < 0 ? "--" : String.format(Locale.US, "%.1f", tps));
		}
		if (element == 5) {
			return "Ping: " + (last.ping < 0 ? "--" : last.ping + " ms");
		}
		if (element == 6) {
			return new SimpleDateFormat("HH:mm:ss").format(new Date());
		}
		return "Totens: " + last.totems;
	}

	/** Where an element is: {x, y, width}. Positions are kept in thousandths of the screen, so they fit any GUI scale. */
	private int[] place(NucleoPainter p, int element, String text) {
		int w = p.textWidth(text) + 8;
		int x = 4;
		int y = 4 + element * 12;
		String saved = props.getProperty("pos." + HUD[element]);
		if (saved != null) {
			String[] parts = saved.split(",");
			try {
				x = Integer.parseInt(parts[0]) * p.width() / 1000;
				y = Integer.parseInt(parts[1]) * p.height() / 1000;
			} catch (RuntimeException e) {
				props.remove("pos." + HUD[element]);
			}
		}
		if (HUD[element].equals(dragging)) {
			x = dragX;
			y = dragY;
		}
		x = Math.max(0, Math.min(x, p.width() - w));
		y = Math.max(0, Math.min(y, p.height() - 11));
		return new int[] {x, y, w};
	}

	private void element(NucleoPainter p, int[] at, String text) {
		if (on("hud.bg")) {
			p.rect(at[0], at[1], at[0] + at[2], at[1] + 11, 0x90000000);
		}
		p.text(text, at[0] + 4, at[1] + 2, COLORS[index("hud.color", COLORS.length)]);
	}

	public void drawHud(NucleoPainter p, Data data, long now) {
		last = data;
		for (int i = 0; i < HUD.length; i++) {
			if (on("hud." + HUD[i])) {
				String text = hudText(i, now);
				element(p, place(p, i, text), text);
			}
		}
		String recording = status.getProperty("recording", "");
		if (!recording.isEmpty()) {
			String text = "Gravando travadas " + recording + " - mexa a câmera";
			int x = (p.width() - p.textWidth(text)) / 2;
			p.rect(x - 4, 18, x + p.textWidth(text) + 4, 30, 0xC0000000);
			p.text(text, x, 20, 0xFFFFE055);
		}
	}

	public boolean editing() {
		return editing;
	}

	public void resetEditor() {
		editing = false;
		dragging = null;
	}

	/** The finger or the mouse let go: the element stays where it is */
	public void release(int width, int height) {
		if (dragging != null && width > 0 && height > 0) {
			set("pos." + dragging, (Math.max(0, dragX) * 1000 / width) + "," + (Math.max(0, dragY) * 1000 / height));
		}
		dragging = null;
	}

	private void drawEditor(NucleoPainter p, int mouseX, int mouseY) {
		Theme theme = theme();
		if (dragging != null) {
			dragX = mouseX - grabX;
			dragY = mouseY - grabY;
		}
		long now = System.currentTimeMillis();
		for (int i = 0; i < HUD.length; i++) {
			if (on("hud." + HUD[i])) {
				String text = hudText(i, now);
				int[] at = place(p, i, text);
				outline(p, at[0] - 1, at[1] - 1, at[2] + 2, 13, theme.accent);
				element(p, at, text);
			}
		}
		int cx = p.width() / 2;
		int cy = p.height() / 2;
		button(p, theme, cx - 74, cy - 8, 70, 16, "Concluir", true);
		button(p, theme, cx + 4, cy - 8, 70, 16, "Resetar", false);
		String help = "Arraste os HUDs";
		p.text(help, cx - p.textWidth(help) / 2, cy + 14, 0xFFFFFFFF);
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

	private static void outline(NucleoPainter p, int x, int y, int w, int h, int color) {
		p.rect(x, y, x + w, y + 1, color);
		p.rect(x, y + h - 1, x + w, y + h, color);
		p.rect(x, y + 1, x + 1, y + h - 1, color);
		p.rect(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	private static void centered(NucleoPainter p, String text, int x, int y, int w, int color) {
		p.text(text, x + (w - p.textWidth(text)) / 2, y, color);
	}

	private static void button(NucleoPainter p, Theme theme, int x, int y, int w, int h, String text, boolean active) {
		p.rect(x, y, x + w, y + h, active ? theme.accent : theme.card);
		if (theme.bevel) {
			p.rect(x, y, x + w, y + 1, 0x50FFFFFF);
			p.rect(x, y + h - 1, x + w, y + h, 0x80000000);
		}
		centered(p, text, x, y + (h - 8) / 2, w, active ? theme.onAccent : 0xFFFFFFFF);
	}

	private static int[] panel(int width, int height) {
		int w = Math.min(364, width - 12);
		int h = Math.min(192, height - 8);
		return new int[] {(width - w) / 2, (height - h) / 2, w, h};
	}

	private List<Card> cards(int[] box) {
		List<Card> list = new ArrayList<Card>();
		if (tab == 0) {
			for (int i = 0; i < HUD.length; i++) {
				list.add(new Card(TOGGLE, "hud." + HUD[i], HUD_NAMES[i], null));
			}
			list.add(new Card(TOGGLE, "hud.scoreboard", "Scoreboard", null));
			list.add(new Card(TOGGLE, "hud.hotbar", "Hotbar", null));
		} else if (tab == 1) {
			list.add(new Card(TOGGLE, "game.sprint", "Sprint", null));
			list.add(new Card(TOGGLE, "game.bright", "Full Bright", null));
			list.add(new Card(TOGGLE, "game.bob", "Balanço da visão", null));
		} else if (tab == 2) {
			list.add(new Card(CYCLE, "cross.shape", "Formato", SHAPES));
			list.add(new Card(CYCLE, "cross.color", "Cor", COLOR_NAMES));
			list.add(new Card(CYCLE, "cross.size", "Tamanho", SIZES));
			list.add(new Card(CYCLE, "cross.thick", "Espessura", THICK));
			list.add(new Card(CYCLE, "cross.gap", "Abertura", GAPS));
		} else if (tab == 3) {
			list.add(new Card(STABLE, "", "FPS Estável", null));
			list.add(new Card(RECORD, "", "Registrar travadas", null));
			list.add(new Card(TOGGLE, "game.fpsboost", "FPS Boost", null));
			list.add(new Card(TOGGLE, "game.cullbiome", "Culling biomas", null));
			list.add(new Card(TOGGLE, "game.cullcave", "Culling cavernas", null));
			list.add(new Card(INFO, "", "MobileGlues Fix", null));
		} else {
			list.add(new Card(CYCLE, "theme", "Tema", THEME_NAMES));
			list.add(new Card(CYCLE, "hud.color", "Cor do HUD", COLOR_NAMES));
			list.add(new Card(TOGGLE, "hud.bg", "Fundo do HUD", null));
			list.add(new Card(CYCLE, "menu.key", "Tecla do menu", KEYS));
		}
		int space = box[2] - 76;
		int columns = space >= 228 ? 3 : 2;
		int cardW = space / columns;
		for (int i = 0; i < list.size(); i++) {
			Card card = list.get(i);
			card.x = box[0] + 74 + (i % columns) * cardW;
			card.y = box[1] + 22 + (i / columns) * 33;
			card.w = cardW - 3;
		}
		return list;
	}

	public void drawMenu(NucleoPainter p, int mouseX, int mouseY) {
		if (editing) {
			drawEditor(p, mouseX, mouseY);
			return;
		}
		Theme theme = theme();
		int[] box = panel(p.width(), p.height());
		int x = box[0];
		int y = box[1];
		int w = box[2];
		int h = box[3];
		outline(p, x - 1, y - 1, w + 2, h + 2, theme.border);
		p.rect(x, y, x + w, y + h, theme.panel);
		p.rect(x, y, x + 70, y + h, theme.side);
		centered(p, "PLAG", x, y + 7, 70, theme.accent);
		for (int i = 0; i < TABS.length; i++) {
			button(p, theme, x + 3, y + 22 + i * 19, 64, 17, TABS[i], i == tab);
		}
		button(p, theme, x + 3, y + h - 20, 64, 17, "Editar HUD", false);
		outline(p, x + 3, y + h - 20, 64, 17, theme.accent);
		p.text(TABS[tab], x + 76, y + 8, 0xFFFFFFFF);
		for (Card card : cards(box)) {
			boolean hover = mouseX >= card.x && mouseX < card.x + card.w && mouseY >= card.y && mouseY < card.y + 30;
			p.rect(card.x, card.y, card.x + card.w, card.y + 30, theme.card);
			if (hover || theme.bevel) {
				outline(p, card.x, card.y, card.w, 30, hover ? theme.accent : theme.border);
			}
			centered(p, card.label, card.x, card.y + 5, card.w, 0xFFFFFFFF);
			String value;
			boolean active = false;
			if (card.kind == CYCLE) {
				value = card.values[index(card.key, card.values.length)];
			} else if (card.kind == TOGGLE) {
				active = on(card.key);
				value = active ? "ATIVADO" : "OFF";
			} else if (card.kind == STABLE) {
				String said = status.getProperty("fpsStable");
				active = "true".equals(said);
				value = said == null ? "Sem Launcher" : active ? "ATIVADO" : "OFF";
			} else if (card.kind == RECORD) {
				String recording = status.getProperty("recording", "");
				active = !recording.isEmpty();
				value = status.getProperty("theme") == null ? "Sem Launcher" : active ? recording : "INICIAR";
			} else {
				value = System.getProperty("nucleo.preload") != null ? "ligado" : "no Launcher";
			}
			p.rect(card.x + 6, card.y + 16, card.x + card.w - 6, card.y + 27, active ? theme.accent : 0x60000000);
			centered(p, value, card.x, card.y + 18, card.w, active ? theme.onAccent : 0xFFCFCFCF);
		}
	}

	public int clickMenu(int mouseX, int mouseY, int width, int height, NucleoPainter measure) {
		if (editing) {
			int cx = width / 2;
			int cy = height / 2;
			if (mouseY >= cy - 8 && mouseY < cy + 8 && mouseX >= cx - 74 && mouseX < cx - 4) {
				resetEditor();
				return HANDLED;
			}
			if (mouseY >= cy - 8 && mouseY < cy + 8 && mouseX >= cx + 4 && mouseX < cx + 74) {
				for (String id : HUD) {
					set("pos." + id, null);
				}
				return HANDLED;
			}
			return NOTHING;
		}
		int[] box = panel(width, height);
		int x = box[0];
		int y = box[1];
		if (mouseX >= x && mouseX < x + 70) {
			for (int i = 0; i < TABS.length; i++) {
				if (mouseY >= y + 22 + i * 19 && mouseY < y + 39 + i * 19) {
					tab = i;
					return HANDLED;
				}
			}
			if (mouseY >= y + box[3] - 20 && mouseY < y + box[3] - 3) {
				editing = true;
				return HANDLED;
			}
			return NOTHING;
		}
		for (Card card : cards(box)) {
			if (mouseX < card.x || mouseX >= card.x + card.w || mouseY < card.y || mouseY >= card.y + 30) {
				continue;
			}
			if (card.kind == CYCLE) {
				set(card.key, String.valueOf((index(card.key, card.values.length) + 1) % card.values.length));
			} else if (card.kind == TOGGLE) {
				set(card.key, String.valueOf(!on(card.key)));
			} else if (card.kind == STABLE && status.getProperty("fpsStable") != null) {
				boolean next = !"true".equals(status.getProperty("fpsStable"));
				request("fpsStable=" + next);
				status.setProperty("fpsStable", String.valueOf(next));
				lastPoll = System.currentTimeMillis() + 1000L;
			} else if (card.kind == RECORD && status.getProperty("theme") != null) {
				request("record");
				//the menu closes, so the player can move the camera while it records
				return CLOSE;
			}
			return HANDLED;
		}
		return NOTHING;
	}

	/** In the editor: takes the element under the pointer (needs the text width, so it gets a painter) */
	public boolean grab(NucleoPainter p, int mouseX, int mouseY) {
		if (!editing) {
			return false;
		}
		long now = System.currentTimeMillis();
		for (int i = HUD.length - 1; i >= 0; i--) {
			if (!on("hud." + HUD[i])) {
				continue;
			}
			int[] at = place(p, i, hudText(i, now));
			if (mouseX >= at[0] - 3 && mouseX < at[0] + at[2] + 3 && mouseY >= at[1] - 3 && mouseY < at[1] + 14) {
				dragging = HUD[i];
				grabX = mouseX - at[0];
				grabY = mouseY - at[1];
				dragX = at[0];
				dragY = at[1];
				return true;
			}
		}
		return false;
	}
}
