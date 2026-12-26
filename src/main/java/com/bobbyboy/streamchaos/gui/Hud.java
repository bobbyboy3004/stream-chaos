package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.*;
import com.bobbyboy.streamchaos.chat.Alert;
import com.bobbyboy.streamchaos.chat.Platform;
import com.bobbyboy.streamchaos.events.ChaosEvent;
import java.awt.Color;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Draws the vote panel and the on-screen effects. */
public final class Hud {
	private static final int W = 214, ROW = 26, TOP = 44;
	private static final int[] COLORS = {0xFFFF5C5C, 0xFF4DA6FF, 0xFF5BE37D, 0xFFFFC94D};
	private static final Random GLITCH = new Random();

	private static float controlSlide;
	private static float slide;                      // 0 hidden, 1 fully in
	private static final float[] bars = new float[4]; // smoothed vote shares
	private static long ticks;

	private Hud() {}

	public static void tick() {
		ticks++;
		Engine e = StreamChaos.ENGINE;
		boolean show = e.phase == Engine.Phase.VOTING || (e.phase == Engine.Phase.RESULT && e.ticks < e.phaseLength - 12);
		boolean control = TakeControl.active && slide < 0.1f; // waits for the vote panel to leave
		controlSlide += ((control ? 1 : 0) - controlSlide) * 0.28f;
		slide += ((show ? 1 : 0) - slide) * 0.28f;
		for (int i = 0; i < 4; i++) {
			float want = i < e.options.size() && e.round.total() > 0 ? e.round.count(i) / (float) e.round.total() : 0;
			bars[i] = e.phase == Engine.Phase.VOTING && e.ticks < 3 ? 0 : bars[i] + (want - bars[i]) * 0.2f;
		}
	}

	private static int alpha(int color, int a) { return color & 0xFFFFFF | a << 24; }
	private static int rainbow(float offset) { return 0xFF000000 | Color.HSBtoRGB((ticks % 80) / 80f + offset, 0.55f, 1f); }

	/** Two shades of the same color with a light top-left and dark bottom-right edge, like a Minecraft button. */
	private static void bevel(DrawContext c, int x, int y, int w, int h, int color) {
		c.fill(x, y, x + w, y + h, 0xFF000000);
		c.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
		c.fill(x + 1, y + 1, x + w - 1, y + 2, 0x70FFFFFF);
		c.fill(x + 1, y + 1, x + 2, y + h - 1, 0x70FFFFFF);
		c.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, 0x60000000);
		c.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, 0x60000000);
	}

	/** Blocky box: stepped corners, a hard shadow, a stone-like fill and a border made of colored squares. */
	private static void frame(DrawContext c, int x, int y, int w, int h, int warn) {
		c.fill(x + 4, y + 4, x + w + 4, y + h + 4, 0x60000000);
		c.fill(x + 4, y, x + w - 4, y + h, 0xFF000000);
		c.fill(x, y + 4, x + w, y + h - 4, 0xFF000000);
		c.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF000000);
		for (int py = 6; py < h - 6; py += 8) for (int px = 6; px < w - 6; px += 8) {
			int shade = 0x1C + ((px * 73 ^ py * 151) >> 3 & 3) * 3;
			c.fill(x + px, y + py, x + Math.min(px + 8, w - 6), y + Math.min(py + 8, h - 6), 0xFF000000 | shade << 16 | shade << 8 | shade + 8);
		}
		int step = 4;
		for (int i = 4; i < w - 4; i += step) {
			int end = Math.min(i + step, w - 4);
			c.fill(x + i, y + 2, x + end, y + 5, warn != 0 ? warn : rainbow(i / (float) (w + h)));
			c.fill(x + i, y + h - 5, x + end, y + h - 2, warn != 0 ? warn : rainbow((i + h) / (float) (w + h)));
		}
		for (int i = 4; i < h - 4; i += step) {
			int end = Math.min(i + step, h - 4);
			c.fill(x + 2, y + i, x + 5, y + end, warn != 0 ? warn : rainbow(i / (float) (w + h)));
			c.fill(x + w - 5, y + i, x + w - 2, y + end, warn != 0 ? warn : rainbow((i + w) / (float) (w + h)));
		}
	}

	/** A bar made of little blocks instead of one smooth line. */
	private static void blocks(DrawContext c, int x, int y, int w, int h, float full, int color) {
		int count = w / 5, lit = full <= 0 ? 0 : Math.max(1, Math.round(count * full));
		for (int i = 0; i < count; i++) {
			int bx = x + i * 5;
			c.fill(bx, y, bx + 4, y + h, i < lit ? color : 0xFF0C0C12);
			if (i < lit) {
				c.fill(bx, y, bx + 4, y + 1, 0x70FFFFFF);
				c.fill(bx, y + h - 1, bx + 4, y + h, 0x50000000);
			}
		}
	}

	/** Whole-number sizes only, so every font pixel stays a perfect square. */
	private static void big(DrawContext c, TextRenderer font, String s, int x, int y, int size, int color, boolean shadow) {
		c.getMatrices().pushMatrix();
		c.getMatrices().translate(x, y);
		c.getMatrices().scale(size, size);
		int tx = 0;
		for (int i = 0; i < s.length(); i++) {
			String ch = s.substring(i, i + 1);
			c.drawText(font, ch, tx, 0, color != 0 ? color : rainbow(i * 0.08f), shadow);
			tx += font.getWidth(ch);
		}
		c.getMatrices().popMatrix();
	}

	public static void panel(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		Engine e = StreamChaos.ENGINE;
		if (slide < 0.02f || e.options.isEmpty() || client.options.hudHidden) return;
		TextRenderer font = client.textRenderer;
		boolean result = e.phase == Engine.Phase.RESULT;
		int n = e.options.size(), h = TOP + n * ROW + 20;
		int x = client.getWindow().getScaledWidth() - Math.round((W + 8) * slide), y = Math.max(4, (client.getWindow().getScaledHeight() - h) / 2);
		int left = Math.max(0, e.phaseLength - e.ticks);
		boolean hurry = !result && left <= 100;
		frame(c, x, y, W, h, hurry && ticks % 10 < 5 ? 0xFFFF5555 : 0);

		String title = result ? "CHAT CHOSE" : "TYPE";
		int size = result ? 2 : 3;
		big(c, font, title, x + W / 2 - font.getWidth(title) * size / 2, y + (result ? 14 : 10), size, 0, true);
		if (!result) {
			String secs = String.valueOf((left + 19) / 20);
			big(c, font, secs, x + W - 12 - font.getWidth(secs) * 2, y + 13, 2, hurry && ticks % 10 < 5 ? 0xFFFF5555 : 0xFFFFFFFF, true);
			blocks(c, x + 10, y + 35, W - 20, 4, left / (float) Math.max(1, e.phaseLength), hurry ? 0xFFFF5555 : 0xFFFFFFFF);
		}

		int best = 0;
		for (int i = 0; i < n; i++) best = Math.max(best, e.round.count(i));
		for (int i = 0; i < n; i++) {
			ChaosEvent event = e.options.get(i);
			int ry = y + TOP + i * ROW, color = COLORS[i];
			boolean won = result && i == e.winner, faded = result && !won;
			boolean leading = !result && best > 0 && e.round.count(i) == best;
			if (won) c.fill(x + 7, ry - 1, x + W - 7, ry + ROW - 2, ticks % 8 < 4 ? 0xFFFFFFFF : color);
			c.fill(x + 8, ry, x + W - 8, ry + ROW - 3, 0xFF000000);
			c.fill(x + 9, ry + 1, x + W - 9, ry + ROW - 4, 0xFF2A2A36);
			if (won || leading) c.fill(x + 9, ry + 1, x + W - 9, ry + ROW - 4, alpha(color, won ? 0x70 : 0x40));
			bevel(c, x + 8, ry, 22, ROW - 3, faded ? 0xFF44444F : color);
			String number = String.valueOf(i + 1);
			big(c, font, number, x + 20 - font.getWidth(number), ry + 5, 2, faded ? 0xFF888894 : 0xFFFFFFFF, true);

			String percent = Math.round(bars[i] * 100) + "%";
			int text = faded ? 0xFF888894 : 0xFFFFFFFF;
			String name = fitted(font, event.name, W - 34 - 12 - font.getWidth("100%") - 3);
			if (event.id.equals("take_control") && !faded) big(c, font, name.toUpperCase(), x + 34, ry + 4, 1, 0, true); // the special one
			else c.drawText(font, name, x + 34, ry + 4, text, true);
			c.drawText(font, percent, x + W - 12 - font.getWidth(percent), ry + 4, faded ? text : leading || won ? color : 0xFFB8B8C8, true);
			blocks(c, x + 34, ry + 15, W - 45, 5, bars[i], faded ? 0xFF666672 : color);
		}

		int fy = y + h - 17, total = e.round.total();
		c.drawText(font, result ? fitted(font, e.options.get(e.winner).blurb, W - 22) : total + (total == 1 ? " vote" : " votes"), x + 11, fy, 0xFFFFFFFF, true);
		if (!result) {
			int px = x + W - 11;
			if (e.testMode) c.drawText(font, "TEST", px - font.getWidth("TEST"), fy, 0xFFFFC94D, true);
			else for (Platform p : Platform.values()) if (e.live(p)) {
				px -= 9;
				bevel(c, px, fy - 1, 9, 9, p.color);
				px -= 2;
			}
		}
	}

	/** One key. It lights up and sinks in while chat is pressing it. */
	private static void key(DrawContext c, TextRenderer font, int x, int y, int w, String label, int arrow, TakeControl.Move move, int color) {
		boolean down = TakeControl.pressed(move);
		int sink = down ? 2 : 0;
		c.fill(x, y + 2, x + w, y + 24, 0xFF000000);
		bevel(c, x, y + sink, w, 22, down ? color : 0xFF4A4A58);
		if (arrow < 0) {
			big(c, font, label, x + (w - font.getWidth(label) * (w > 30 ? 1 : 2)) / 2 + 1, y + sink + (w > 30 ? 7 : 4), w > 30 ? 1 : 2, 0xFFFFFFFF, true);
			return;
		}
		int cx = x + w / 2, cy = y + sink + 10;
		for (int i = 0; i < 4; i++) { // left, up, right, down, built from squares
			int near = 2 * i, wide = 2 * i + 2;
			switch (arrow) {
				case 0 -> c.fill(cx - 4 + near, cy - wide / 2 - 1, cx - 2 + near, cy + wide / 2 + 1, 0xFFFFFFFF);
				case 1 -> c.fill(cx - wide / 2 - 1, cy - 4 + near, cx + wide / 2 + 1, cy - 2 + near, 0xFFFFFFFF);
				case 2 -> c.fill(cx + 2 - near, cy - wide / 2 - 1, cx + 4 - near, cy + wide / 2 + 1, 0xFFFFFFFF);
				default -> c.fill(cx - wide / 2 - 1, cy + 2 - near, cx + wide / 2 + 1, cy + 4 - near, 0xFFFFFFFF);
			}
		}
	}

	/** Shows chat which buttons they have, and which ones they are pressing. */
	public static void control(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (controlSlide < 0.02f || !TakeControl.active || client.options.hudHidden) return;
		TextRenderer font = client.textRenderer;
		int h = 176, x = client.getWindow().getScaledWidth() - Math.round((W + 8) * controlSlide), y = Math.max(4, (client.getWindow().getScaledHeight() - h) / 2);
		int left = Math.max(0, TakeControl.INTRO + TakeControl.LENGTH - TakeControl.ticks);
		boolean ready = TakeControl.inCharge(), hurry = ready && left <= 100;
		frame(c, x, y, W, h, hurry && ticks % 10 < 5 ? 0xFFFF5555 : 0);
		big(c, font, "TAKE CONTROL", x + W / 2 - font.getWidth("TAKE CONTROL"), y + 11, 2, 0, true);
		blocks(c, x + 10, y + 31, W - 20, 4, ready ? left / (float) TakeControl.LENGTH : 1, hurry ? 0xFFFF5555 : 0xFFFFFFFF);
		if (!ready) {
			String wait = String.valueOf((TakeControl.INTRO - TakeControl.ticks + 19) / 20), tip = "Chat, get ready to play!";
			big(c, font, wait, x + W / 2 - font.getWidth(wait) * 3, y + 60, 6, 0xFFFFC94D, true);
			c.drawText(font, tip, x + W / 2 - font.getWidth(tip) / 2, y + 122, 0xFFFFFFFF, true);
			String warn = "Your keys and mouse look will lock";
			c.drawText(font, warn, x + W / 2 - font.getWidth(warn) / 2, y + 138, 0xFFB8B8C8, true);
			return;
		}
		int mx = x + 13, lx = x + W - 13 - 82, top = y + 52;
		String move = "MOVE", look = "LOOK";
		c.drawText(font, move, mx + 41 - font.getWidth(move) / 2, y + 41, 0xFF5BE37D, true);
		c.drawText(font, look, lx + 41 - font.getWidth(look) / 2, y + 41, 0xFF4DA6FF, true);
		key(c, font, mx + 28, top, 26, "W", -1, TakeControl.Move.FORWARD, 0xFF5BE37D);
		key(c, font, mx, top + 27, 26, "A", -1, TakeControl.Move.LEFT, 0xFF5BE37D);
		key(c, font, mx + 28, top + 27, 26, "S", -1, TakeControl.Move.BACK, 0xFF5BE37D);
		key(c, font, mx + 56, top + 27, 26, "D", -1, TakeControl.Move.RIGHT, 0xFF5BE37D);
		key(c, font, lx + 28, top, 26, "", 1, TakeControl.Move.LOOK_UP, 0xFF4DA6FF);
		key(c, font, lx, top + 27, 26, "", 0, TakeControl.Move.LOOK_LEFT, 0xFF4DA6FF);
		key(c, font, lx + 28, top + 27, 26, "", 3, TakeControl.Move.LOOK_DOWN, 0xFF4DA6FF);
		key(c, font, lx + 56, top + 27, 26, "", 2, TakeControl.Move.LOOK_RIGHT, 0xFF4DA6FF);
		key(c, font, x + 13, top + 54, W - 26, "SPACE = JUMP", -1, TakeControl.Move.JUMP, 0xFFFFC94D);
		String say = "Type: w, a, s, d, jump, look left";
		c.drawText(font, say, x + W / 2 - font.getWidth(say) / 2, y + 137, 0xFFFFFFFF, true);
		c.drawText(font, TakeControl.LATEST.isEmpty() ? "Waiting for chat..." : fitted(font, "> " + String.join(", ", TakeControl.LATEST), W - 22), x + 11, y + h - 23, 0xFFFFC94D, true);
	}

	private static String fitted(TextRenderer font, String s, int width) {
		return font.getWidth(s) <= width ? s : font.trimToWidth(s, width - 6) + "...";
	}

	private static final String[] HEART = {".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."};
	private static final String[] GEM = {".XXXXX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."};

	private static void picture(DrawContext c, String[] rows, int x, int y, int color) {
		for (int pass = 0; pass < 2; pass++)
			for (int r = 0; r < rows.length; r++) for (int i = 0; i < rows[r].length(); i++) {
				if (rows[r].charAt(i) != 'X') continue;
				int px = x + i * 2, py = y + r * 2;
				if (pass == 0) c.fill(px - 1, py - 1, px + 3, py + 3, 0xFF000000);
				else c.fill(px, py, px + 2, py + 2, r == 1 && i < 3 ? 0xFFFFFFFF : color);
			}
	}

	/** Bigger donations get a fancier color, and the biggest get a rainbow. */
	private static int tier(double usd) {
		return usd >= 50 ? 0 : usd >= 20 ? 0xFFFF5C5C : usd >= 10 ? 0xFFFFC94D : usd >= 5 ? 0xFF5BE37D : 0xFF4DA6FF;
	}

	public static void alerts(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (Alerts.SHOWN.isEmpty() || client.options.hudHidden) return;
		TextRenderer font = client.textRenderer;
		ChaosConfig.Corner corner = StreamChaos.CONFIG.corner;
		boolean right = corner == ChaosConfig.Corner.TOP_RIGHT || corner == ChaosConfig.Corner.BOTTOM_RIGHT;
		boolean bottom = corner == ChaosConfig.Corner.BOTTOM_LEFT || corner == ChaosConfig.Corner.BOTTOM_RIGHT;
		int w = Alerts.WIDTH, y = bottom ? client.getWindow().getScaledHeight() - 8 : 6;
		for (Alerts.Card card : Alerts.SHOWN) {
			Alert a = card.alert;
			boolean donation = a.kind() == Alert.Kind.DONATION;
			int h = card.height(), in = Math.round((w + 10) * card.slide), color = donation ? tier(a.usd()) : 0xFFFF7BC0;
			int x = right ? client.getWindow().getScaledWidth() - in : in - w - 4, top = bottom ? y - h : y;
			frame(c, x, top, w, h, color);
			picture(c, donation ? GEM : HEART, x + 11, top + 12, color == 0 ? rainbow(0.3f) : color);
			big(c, font, fitted(font, a.user(), w - 44), x + 32, top + 10, 1, color == 0 ? 0 : 0xFFFFFFFF, true);
			c.drawText(font, fitted(font, a.what(), w - 44), x + 32, top + 21, color == 0 ? rainbow(0) : color, true);
			for (int i = 0; i < card.lines.size(); i++) c.drawText(font, card.lines.get(i), x + 12, top + 34 + i * 10, 0xFFFFFFFF, true);
			if (donation) blocks(c, x + 12, top + h - 11, w - 24, 3, card.left / (float) card.total, color == 0 ? rainbow(0) : color);
			y = bottom ? top - 7 : top + h + 7;
		}
	}

	public static void effects(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null) return;
		int w = client.getWindow().getScaledWidth(), h = client.getWindow().getScaledHeight();
		if (ClientFx.blurry) {
			// The game allows one blur per frame and menus use it, so only blur when no menu is open
			if (client.currentScreen == null) c.applyBlur();
			c.fill(0, 0, w, h, 0x28FFFFFF);
		}
		if (ClientFx.disco) c.fill(0, 0, w, h, alpha(rainbow(0), 0x48));
		if (ClientFx.tunnel) tunnel(c, w, h);
		if (ClientFx.glitch) glitch(c, client.textRenderer, w, h);
		if (!ClientFx.letter.isEmpty()) letter(c, client.textRenderer, w);
	}

	private static void tunnel(DrawContext c, int w, int h) {
		double r = h * 0.2 + Math.sin(ticks * 0.1) * 4;
		for (int y = 0; y < h; y += 8) {
			double dy = y + 4 - h / 2.0;
			int half = Math.abs(dy) < r ? (int) Math.sqrt(r * r - dy * dy) / 8 * 8 : 0;
			c.fill(0, y, w / 2 - half, y + 8, 0xFF000000);
			c.fill(w / 2 + half, y, w, y + 8, 0xFF000000);
		}
	}

	private static void glitch(DrawContext c, TextRenderer font, int w, int h) {
		GLITCH.setSeed(ticks / 2 * 31L); // same picture for two ticks, then it jumps
		int[] colors = {0xFFFF00FF, 0xFF00FFFF, 0xFFFFFFFF, 0xFF00FF00, 0xFF000000, 0xFFFF0044};
		for (int i = 0; i < 70; i++) {
			// Particles crowd around the edges, so the middle stays playable
			double angle = GLITCH.nextDouble() * Math.PI * 2, far = 0.32 + GLITCH.nextDouble() * 0.3;
			int x = (int) (w / 2.0 + Math.cos(angle) * w * far), y = (int) (h / 2.0 + Math.sin(angle) * h * far);
			x -= x % 4;
			y -= y % 4;
			int size = 4 * (1 + GLITCH.nextInt(2));
			c.fill(x, y, x + size * (1 + GLITCH.nextInt(4)), y + size, alpha(colors[GLITCH.nextInt(colors.length)], 0xC0));
		}
		for (int i = 0; i < 3; i++) {
			int y = GLITCH.nextInt(h), tall = 1 + GLITCH.nextInt(6), shift = GLITCH.nextInt(30) - 15;
			c.fill(shift, y, w + shift, y + tall, 0x4000FFFF);
			c.fill(-shift, y + 1, w - shift, y + 1 + tall, 0x40FF0044);
		}
		if (ticks % 40 < 6) c.drawText(font, "ERR0R_" + GLITCH.nextInt(9999), GLITCH.nextInt(Math.max(1, w - 80)), GLITCH.nextInt(Math.max(1, h - 10)), 0xFFFF00FF, true);
	}

	private static void letter(DrawContext c, TextRenderer font, int w) {
		String letter = ClientFx.letter;
		boolean hurry = ClientFx.letterTicks < 100;
		frame(c, w / 2 - 36, 14, 72, 88, hurry && ticks % 10 < 5 ? 0xFFFF5555 : 0);
		int size = hurry && ticks % 10 < 5 ? 7 : 6;
		big(c, font, letter, w / 2 - font.getWidth(letter) * size / 2 + size / 2, 52 - size * 7 / 2, size, hurry ? 0xFFFF5555 : 0xFFFFFFFF, true);
		String secs = (ClientFx.letterTicks + 19) / 20 + "s";
		c.drawText(font, secs, w / 2 - font.getWidth(secs) / 2, 84, 0xFFFFC94D, true);
		String tip = "Stand on a block that starts with " + letter + "!";
		c.drawText(font, tip, w / 2 - font.getWidth(tip) / 2, 110, 0xFFFFFFFF, true);
	}
}
