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
	private static final int W = 222, ROW = 26, TOP = 44, TILE = 30;
	private static final int[] COLORS = {0xFFFF5C5C, 0xFF4DA6FF, 0xFF5BE37D, 0xFFFFC94D};
	private static final Random GLITCH = new Random();

	private static float controlSlide, chaosSlide;
	private static float slide;                      // 0 hidden, 1 fully in
	private static final float[] bars = new float[4]; // smoothed vote shares
	private static long ticks;

	private Hud() {}

	public static void tick() {
		ticks++;
		Engine e = StreamChaos.ENGINE;
		boolean show = e.phase == Engine.Phase.VOTING || e.phase == Engine.Phase.DONOR_PICK || (e.phase == Engine.Phase.RESULT && e.ticks < e.phaseLength - 12);
		chaosSlide += ((e.phase == Engine.Phase.DONOR_CHAOS && !TakeControl.active ? 1 : 0) - chaosSlide) * 0.28f;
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

	private static float boardSize() { return StreamChaos.CONFIG.boardSize / 100f; }

	/** Swaps some letters for junk, so text looks broken. */
	private static String broken(String text, int oneIn) {
		StringBuilder b = new StringBuilder(text);
		Random r = new Random(ticks / 3 * 977 + text.hashCode());
		for (int i = 0; i < b.length(); i++) if (b.charAt(i) != ' ' && r.nextInt(oneIn) == 0) b.setCharAt(i, "#%&@$?!/\\X0".charAt(r.nextInt(11)));
		return b.toString();
	}

	/** Colored slices and squares over the board during super chaos. */
	private static void glitchBoard(DrawContext c, int x, int y, int w, int h) {
		Random r = new Random(ticks / 3 * 31L);
		for (int i = 0; i < 5; i++) {
			int gy = y + r.nextInt(h), shift = r.nextInt(17) - 8, tall = 1 + r.nextInt(4);
			c.fill(x + shift, gy, x + w + shift, gy + tall, 0x5000FFFF);
			c.fill(x - shift, gy + 2, x + w - shift, gy + 2 + tall, 0x50FF0044);
		}
		for (int i = 0; i < 14; i++) {
			int size = 4 * (1 + r.nextInt(2)), gx = x - 8 + r.nextInt(w + 12), gy = y - 6 + r.nextInt(h + 8);
			int gw = size * (1 + r.nextInt(3));
			if (gx < x + 10 + TILE && gx + gw > x + 6) continue; // never hide the numbers
			c.fill(gx, gy, gx + gw, gy + size, alpha(new int[] {0xFFFF00FF, 0xFF00FFFF, 0xFFFF0044, 0xFF000000}[r.nextInt(4)], 0xB0));
		}
	}

	public static void panel(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		Engine e = StreamChaos.ENGINE;
		if (slide < 0.02f || e.options.isEmpty() || client.options.hudHidden) return;
		TextRenderer font = client.textRenderer;
		boolean result = e.phase == Engine.Phase.RESULT, donor = e.donor != null, chaos = e.superChaos();
		float scale = boardSize();
		c.getMatrices().pushMatrix();
		c.getMatrices().scale(scale, scale);
		int screenW = Math.round(client.getWindow().getScaledWidth() / scale), screenH = Math.round(client.getWindow().getScaledHeight() / scale);
		int n = e.options.size(), h = TOP + n * ROW + 20;
		int x = screenW - Math.round((W + 8) * slide), y = Math.max(4, (screenH - h) / 2);
		if (chaos) { // the whole board shakes
			Random shake = new Random(ticks / 2 * 53L);
			x += shake.nextInt(5) - 2;
			y += shake.nextInt(5) - 2;
		}
		int left = Math.max(0, e.phaseLength - e.ticks);
		boolean hurry = !result && left <= 100;
		int red = ticks % 20 < 10 ? 0xFFFF2020 : 0xFF8B0000;
		frame(c, x, y, W, h, chaos ? red : hurry && ticks % 10 < 5 ? 0xFFFF5555 : 0);

		String title = result ? (donor ? "DONOR CHOSE" : "CHAT CHOSE") : donor ? "YOU PICK!" : "TYPE";
		int size = result || donor ? 2 : 3;
		String shown = chaos ? broken(title, 6) : title;
		big(c, font, shown, x + W / 2 - font.getWidth(title) * size / 2, y + (size == 2 ? 14 : 10), size, chaos ? 0xFFFF3030 : 0, true);
		if (!result) {
			String secs = String.valueOf((left + 19) / 20);
			big(c, font, secs, x + W - 12 - font.getWidth(secs) * 2, y + 13, 2, hurry && ticks % 10 < 5 ? 0xFFFF5555 : 0xFFFFFFFF, true);
			blocks(c, x + 10, y + 35, W - 20, 4, left / (float) Math.max(1, e.phaseLength), hurry || chaos ? 0xFFFF5555 : 0xFFFFFFFF);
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
			c.fill(x + 9, ry + 1, x + W - 9, ry + ROW - 4, chaos ? 0xFF3A1016 : 0xFF2A2A36);
			if (won || leading) c.fill(x + 9, ry + 1, x + W - 9, ry + ROW - 4, alpha(color, won ? 0x70 : 0x40));
			bevel(c, x + 8, ry, TILE, ROW - 3, faded ? 0xFF44444F : color);
			String number = String.valueOf(e.round.code(i)); // never scrambled, because people have to type it
			big(c, font, number, x + 9 + TILE / 2 - font.getWidth(number), ry + 5, 2, faded ? 0xFF888894 : 0xFFFFFFFF, true);

			int text = faded ? 0xFF888894 : 0xFFFFFFFF, nx = x + 12 + TILE;
			String percent = donor ? "" : Math.round(bars[i] * 100) + "%";
			String name = fitted(font, event.name, W - TILE - 24 - (donor ? 0 : font.getWidth("100%") + 3));
			if (event.id.equals("take_control") && !faded) big(c, font, name.toUpperCase(), nx, ry + 4, 1, 0, true); // the special one
			else c.drawText(font, name, nx, ry + 4, text, true);
			c.drawText(font, percent, x + W - 12 - font.getWidth(percent), ry + 4, faded ? text : leading || won ? color : 0xFFB8B8C8, true);
			if (donor) c.drawText(font, fitted(font, event.blurb, W - TILE - 24), nx, ry + 13, faded ? text : 0xFFB8B8C8, true);
			else blocks(c, nx, ry + 15, W - TILE - 23, 5, bars[i], faded ? 0xFF666672 : color);
		}

		int fy = y + h - 17, total = e.round.total();
		String foot = result ? e.options.get(e.winner).blurb : donor ? e.donor.user() + ", type a number!" : chaos ? "SUPER CHAOS  round " + (Engine.SUPER_ROUNDS + 1 - e.superLeft) + " of " + Engine.SUPER_ROUNDS : total + (total == 1 ? " vote" : " votes");
		c.drawText(font, fitted(font, foot, W - (chaos && !result ? 60 : 22)), x + 11, fy, donor && !result ? 0xFFFFC94D : chaos ? 0xFFFF7070 : 0xFFFFFFFF, true);
		if (!result && !donor) {
			int px = x + W - 11;
			if (e.testMode) c.drawText(font, "TEST", px - font.getWidth("TEST"), fy, 0xFFFFC94D, true);
			else for (Platform p : Platform.values()) if (e.live(p)) {
				px -= 9;
				bevel(c, px, fy - 1, 9, 9, p.color);
				px -= 2;
			}
		}
		if (chaos) glitchBoard(c, x, y, W, h);
		c.getMatrices().popMatrix();
	}

	/** $500: one person is in charge. Shows them which events they can type. */
	public static void donorChaos(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		Engine e = StreamChaos.ENGINE;
		if (chaosSlide < 0.02f || e.donor == null || client.options.hudHidden) return;
		TextRenderer font = client.textRenderer;
		float scale = boardSize();
		c.getMatrices().pushMatrix();
		c.getMatrices().scale(scale, scale);
		int screenW = Math.round(client.getWindow().getScaledWidth() / scale), screenH = Math.round(client.getWindow().getScaledHeight() / scale);
		int h = 188, x = screenW - Math.round((W + 8) * chaosSlide), y = Math.max(4, (screenH - h) / 2), left = Math.max(0, e.phaseLength - e.ticks);
		frame(c, x, y, W, h, 0);
		big(c, font, "DONATE CHAOS", x + W / 2 - font.getWidth("DONATE CHAOS"), y + 11, 2, 0, true);
		blocks(c, x + 10, y + 31, W - 20, 4, left / (float) Math.max(1, e.phaseLength), 0xFFFFC94D);
		String who = fitted(font, e.donor.user(), W - 24), boss = "IS IN CHARGE";
		c.drawText(font, who, x + W / 2 - font.getWidth(who) / 2, y + 42, 0xFFFFC94D, true);
		c.drawText(font, boss, x + W / 2 - font.getWidth(boss) / 2, y + 53, 0xFFFFFFFF, true);
		String tip = "Type any event in chat:";
		c.drawText(font, tip, x + 12, y + 69, 0xFFB8B8C8, true);
		java.util.List<ChaosEvent> all = com.bobbyboy.streamchaos.events.Events.ALL;
		int page = (int) (ticks / 70 % ((all.size() + 6) / 7)); // a new page every few seconds
		for (int i = 0; i < 7 && page * 7 + i < all.size(); i++)
			c.drawText(font, fitted(font, "> " + all.get(page * 7 + i).name, W - 26), x + 14, y + 81 + i * 11, COLORS[i % 4], true);
		c.drawText(font, fitted(font, e.lastPick.isEmpty() ? "Waiting..." : "Now: " + e.lastPick, W - 24), x + 12, y + h - 20, 0xFFFF7070, true);
		c.getMatrices().popMatrix();
	}

	/** Text as wide as fits, in whole steps so the pixels stay square. */
	private static void huge(DrawContext c, TextRenderer font, String text, String shown, int w, int cy, int most, int color, int dx, int dy) {
		int size = Math.max(1, Math.min(most, (w - 24) / Math.max(1, font.getWidth(text))));
		big(c, font, shown, w / 2 - font.getWidth(text) * size / 2 + dx, cy - size * 4 + dy, size, color, true);
	}

	/** Black screen, glitches, then SUPER CHAOS MODE. Nothing here strobes, to stay safe for viewers with epilepsy. */
	public static void superIntro(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		Engine e = StreamChaos.ENGINE;
		TextRenderer font = client.textRenderer;
		int w = client.getWindow().getScaledWidth(), h = client.getWindow().getScaledHeight();
		if (e.phase == Engine.Phase.SUPER_INTRO) {
			int t = e.ticks;
			int dark = Math.max(0, Math.min(255, t < 30 ? t * 255 / 30 : (Engine.INTRO - t) * 255 / 20));
			c.fill(0, 0, w, h, alpha(0, dark));
			if (t > 8 && t < Engine.INTRO - 12) glitch(c, font, w, h);
			if (t >= 60 && t < Engine.INTRO - 8) {
				Random shake = new Random(ticks / 2 * 71L);
				int dx = shake.nextInt(7) - 3, dy = shake.nextInt(5) - 2;
				String text = "SUPER CHAOS", shown = t < 80 ? broken(text, 2) : broken(text, 14);
				huge(c, font, text, shown, w, h / 2 - 22, 8, 0xFF00FFFF, dx - 3, dy);
				huge(c, font, text, shown, w, h / 2 - 22, 8, 0xFFFF0044, dx + 3, dy);
				huge(c, font, text, shown, w, h / 2 - 22, 8, 0xFFFFFFFF, dx, dy);
				if (t > 75) huge(c, font, "MODE", "MODE", w, h / 2 + 34, 6, 0xFFFF3030, -dx, dy);
				if (t > 95) huge(c, font, "5 rounds. Every event is worse.", "5 rounds. Every event is worse.", w, h / 2 + 76, 1, 0xFFFFC94D, 0, 0);
			}
		} else if (e.bannerTicks > 0 && !client.options.hudHidden) {
			huge(c, font, e.banner, e.banner, w, h / 3, 3, 0, 0, 0);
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
		float scale = boardSize();
		c.getMatrices().pushMatrix();
		c.getMatrices().scale(scale, scale);
		int h = 176, x = Math.round(client.getWindow().getScaledWidth() / scale) - Math.round((W + 8) * controlSlide), y = Math.max(4, (Math.round(client.getWindow().getScaledHeight() / scale) - h) / 2);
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
			c.getMatrices().popMatrix();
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
		c.getMatrices().popMatrix();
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
		float size = StreamChaos.CONFIG.cardSize / 100f;
		int screenW = client.getWindow().getScaledWidth(), screenH = client.getWindow().getScaledHeight(), w = Alerts.WIDTH;
		for (boolean front : new boolean[] {false, true}) {
		float y = bottom ? screenH - 6 : 6;
		for (Alerts.Card card : Alerts.SHOWN) {
			int h = card.height();
			float in = (w + 10) * size * card.slide, cornerX = right ? screenW - in : in - (w + 4) * size, cornerY = bottom ? y - h * size : y;
			// Big donations start large in the middle, then fly to the corner
			float large = Math.max(size, screenW * 0.44f / w), p = card.big < 0.01f ? 0 : card.big;
			float scale = size + (large - size) * p;
			if (front == p > 0) {
			c.getMatrices().pushMatrix();
			c.getMatrices().translate(cornerX + ((screenW - w * large) / 2 - cornerX) * p, cornerY + (screenH * 0.38f - h * large / 2 - cornerY) * p);
			c.getMatrices().scale(scale, scale);
			card(c, font, card, w, h);
			c.getMatrices().popMatrix();
			}
			y += (bottom ? -1 : 1) * (h + 7) * size * (1 - p);
		}
		}
	}

	private static void card(DrawContext c, TextRenderer font, Alerts.Card card, int w, int h) {
		Alert a = card.alert;
		boolean donation = a.kind() == Alert.Kind.DONATION;
		int color = donation ? tier(a.usd()) : 0xFFFF7BC0;
		frame(c, 0, 0, w, h, color);
		picture(c, donation ? GEM : HEART, 11, 12, color == 0 ? rainbow(0.3f) : color);
		big(c, font, fitted(font, a.user(), w - 44), 32, 10, 1, color == 0 ? 0 : 0xFFFFFFFF, true);
		c.drawText(font, fitted(font, a.what(), w - 44), 32, 21, color == 0 ? rainbow(0) : color, true);
		for (int i = 0; i < card.lines.size(); i++) c.drawText(font, card.lines.get(i), 12, 34 + i * 10, 0xFFFFFFFF, true);
		if (donation) blocks(c, 12, h - 11, w - 24, 3, card.left / (float) card.total, color == 0 ? rainbow(0) : color);
	}

	public static void effects(DrawContext c) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null) return;
		int w = client.getWindow().getScaledWidth(), h = client.getWindow().getScaledHeight();
		if (ClientFx.blurry) {
			// The game allows one blur per frame and menus use it, so only blur when no menu is open
			if (client.currentScreen == null) c.applyBlur();
			c.fill(0, 0, w, h, alpha(0xFFFFFF, 0x28 + ClientFx.level * 0x28));
		}
		if (ClientFx.disco) c.fill(0, 0, w, h, alpha(rainbow(0), 0x48 + ClientFx.level * 0x18));
		if (ClientFx.tunnel) tunnel(c, w, h);
		if (ClientFx.glitch) glitch(c, client.textRenderer, w, h);
		silly(c, client.textRenderer, w, h);
		if (!ClientFx.letter.isEmpty()) letter(c, client.textRenderer, w);
	}

	private static final String[] ADS = {"YOU WON A FREE DIRT BLOCK!", "HOT CREEPERS IN YOUR AREA", "Your Minecraft is out of date", "Click here for 64 sticks", "Doctors hate this villager", "Download more RAM", "Hrmmm? Hrmmmmm!", "1 new message from Steve"};

	/** The funny screen events. */
	private static void silly(DrawContext c, TextRenderer font, int w, int h) {
		int level = ClientFx.level;
		if (ClientFx.movie) {
			int bar = h * (16 + level * 7) / 100;
			c.fill(0, 0, w, bar, 0xFF000000);
			c.fill(0, h - bar, w, h, 0xFF000000);
		}
		if (ClientFx.oldTv) {
			c.fill(0, 0, w, h, 0x30305030 + (level * 0x20 << 24));
			for (int y = (int) (ticks % 4); y < h; y += 4) c.fill(0, y, w, y + 1 + level, 0x60000000);
			int band = (int) (ticks * 3 % (h + 60)) - 60;
			c.fill(0, band, w, band + 40, 0x20FFFFFF);
		}
		if (ClientFx.censored) {
			int bw = w * (28 + level * 14) / 100, bh = h * (20 + level * 12) / 100;
			int x = w / 2 - bw / 2 + (int) (Math.sin(ticks * 0.05) * w * 0.08), y = h / 2 - bh / 2 + (int) (Math.cos(ticks * 0.07) * h * 0.08);
			c.fill(x, y, x + bw, y + bh, 0xFF000000);
			big(c, font, "CENSORED", x + bw / 2 - font.getWidth("CENSORED"), y + bh / 2 - 7, 2, 0xFFFFFFFF, false);
		}
		if (ClientFx.snow) {
			Random r = new Random(5);
			for (int i = 0; i < 160 * (1 + level); i++) {
				int size = 4 + r.nextInt(3) * 4, x = r.nextInt(w), y = (int) ((r.nextInt(h) + ticks * (0.2 + r.nextDouble() * 0.5)) % h);
				c.fill(x, y, x + size, y + size, 0xD8FFFFFF);
			}
		}
		if (ClientFx.ads) {
			Random r = new Random(ticks / 60 * 13L);
			for (int i = 0; i < 4 + level * 4; i++) {
				String ad = ADS[r.nextInt(ADS.length)];
				int aw = font.getWidth(ad) + 16, x = r.nextInt(Math.max(1, w - aw)), y = r.nextInt(Math.max(1, h - 50));
				bevel(c, x, y, aw, 40, 0xFFC6C6C6);
				c.fill(x + 2, y + 2, x + aw - 2, y + 13, 0xFF2040C0);
				c.drawText(font, "x", x + aw - 10, y + 3, 0xFFFFFFFF, false);
				c.drawText(font, ad, x + 8, y + 21, COLORS[i % 4] & 0xFF7F7F7F, false);
			}
		}
		if (ClientFx.wChat) {
			Random r = new Random(9);
			for (int i = 0; i < 40 * (1 + level); i++) {
				int size = 1 + r.nextInt(4), x = r.nextInt(w), y = h - (int) ((r.nextInt(h * 2) + ticks * (1 + size)) % (h + 40));
				big(c, font, "W", x, y, size, COLORS[r.nextInt(4)], true);
			}
		}
		if (ClientFx.battery) {
			c.fill(0, 0, w, h, alpha(0, 0x70 + level * 0x30));
			int x = w / 2 - 40, y = h / 2 - 50;
			c.fill(x, y, x + 80, y + 36, 0xFFFFFFFF);
			c.fill(x + 80, y + 10, x + 86, y + 26, 0xFFFFFFFF);
			c.fill(x + 4, y + 4, x + 76, y + 32, 0xFF202020);
			if (ticks % 20 < 12) c.fill(x + 7, y + 7, x + 15, y + 29, 0xFFFF3030);
			String text = "1% battery left";
			c.drawText(font, text, w / 2 - font.getWidth(text) / 2, y + 44, 0xFFFF6060, true);
		}
		if (ClientFx.boo) {
			c.fill(0, 0, w, h, 0xC0000000);
			huge(c, font, "BOO!", "BOO!", w, h / 2, 16, 0xFFFF3030, (int) (ticks % 4) - 2, (int) (ticks % 3) - 1);
		}
		if (ClientFx.fakeDeath) {
			c.fill(0, 0, w, h, 0xA0500000);
			big(c, font, "You Died!", w / 2 - font.getWidth("You Died!"), h / 4 + 10, 2, 0xFFFFFFFF, true);
			String text = "Just kidding! Keep playing!";
			c.drawText(font, text, w / 2 - font.getWidth(text) / 2, h / 4 + 44, 0xFFFFFF55, true);
		}
		if (ClientFx.countdown > 0) {
			int left = (ClientFx.countdown - 60) / 20 + 1;
			String text = ClientFx.countdown <= 60 ? "...nothing happened." : String.valueOf(left);
			huge(c, font, text, text, w, h / 3, ClientFx.countdown <= 60 ? 2 : 9, ClientFx.countdown <= 60 ? 0xFFFFFFFF : 0xFFFF5555, 0, 0);
		}
	}

	private static void tunnel(DrawContext c, int w, int h) {
		double r = h * (0.2 - ClientFx.level * 0.05) + Math.sin(ticks * 0.1) * 4;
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
		for (int i = 0; i < 70 * (1 + ClientFx.level); i++) {
			// Particles crowd around the edges, so the middle stays playable
			double angle = GLITCH.nextDouble() * Math.PI * 2, far = 0.32 - ClientFx.level * 0.1 + GLITCH.nextDouble() * 0.3;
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
