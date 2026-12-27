package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.Secrets;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** How secret events look: the order in huge red letters, and the red takeover with its pop-ups. All pictures here are original. */
final class SecretHud {
	// K black, D dark red, R red, P bright red, W pinkish white
	private static final String[][] PICTURES = {
		{ // screaming cat
			"..KK......KK..", ".KRRK....KRRK.", ".KRPRKKKKRPRK.", ".KRRRRRRRRRRK.", "KRRWWRRRRWWRRK", "KRRWKRRRRKWRRK", "KRRWWRRRRWWRRK", "KRRRRRDDRRRRRK", "KRRRKKKKKKRRRK", ".KRRKDPPDKRRK.", ".KRRKDPPDKRRK.", "..KRRKKKKRRK..", "...KKKKKKKK..."},
		{ // potato that stares
			"....KKKKKK....", "..KKRRRRRRKK..", ".KRRRRRRRRRRK.", ".KRRRRRRDRRRK.", "KRRWWWRRWWWRRK", "KRRWKWRRWKWRRK", "KRRWWWRRWWWRRK", "KRDRRRRRRRRRRK", "KRRRRRRRRRDRRK", "KRRRKKKKKKRRRK", ".KRRRRRRRRRRK.", ".KKRRDRRRRRKK.", "...KKKKKKKK..."},
		{ // smug duck
			"....KKKKK.....", "...KPPPPPK....", "..KPPPPPPPK...", "..KPKKPKKPK...", "..KPPPPPPPKKK.", "..KPPPPPPRRRRK", "..KPPPPPKRRKK.", "...KPPPPPKKK..", "..KPPPPPPPPPK.", ".KPPPPDDDPPPPK", ".KPPPPPDDPPPK.", "..KPPPPPPPPK..", "...KKKKKKKK..."},
		{ // laughing skull
			"...KKKKKKKK...", "..KWWWWWWWWK..", ".KWWWWWWWWWWK.", ".KWWWWWWWWWWK.", ".KWDDDWWDDDWK.", ".KWDPDWWDPDWK.", ".KWDDDWWDDDWK.", ".KWWWWKKWWWWK.", "..KWWWWWWWWK..", "..KWKWKWKWKK..", "...KPPPPPPK...", "...KWKWKWKK...", "....KKKKKK...."},
		{ // buff chicken
			"......KK......", ".....KPPK.....", ".....KWWWK....", ".....KKWKKK...", ".....KWWKRRK..", ".KKK.KWWKKK...", "KRRRKKWWKKKKK.", "KRRRRWWWWRRRRK", ".KRRKRRRRKRRRK", "..KK.KRRRKKKK.", ".....KDDDK....", ".....KRKRK....", "....KKKKKKK..."},
		{ // sad cube
			"KKKKKKKKKKKKKK", "KRRRRRRRRRRRRK", "KRRRRRRRRRRRRK", "KRDDDRRRRDDDRK", "KRWWWRRRRWWWRK", "KRWKKRRRRKKWRK", "KRPRRRRRRRRPRK", "KRPRRRRRRRRPRK", "KRRRKKKKKKRRRK", "KRRKRRRRRRKRRK", "KRPRRRRRRRRPRK", "KRRRRRRRRRRRRK", "KKKKKKKKKKKKKK"},
		{ // dancing worm
			".....KKKKK....", "....KPPPPPK...", "....KPKPKPK...", "....KPPPPPK...", "....KPKKKPK...", ".....KPPPK....", "..KK.KRRRK.KK.", "..KPKKRRRKKPK.", "...KPRRRRRPK..", "....KKRRRKK...", "...KRRRRK.....", "..KRRRRK......", "..KKKKKKKKKK.."},
		{ // three eyes
			"......KKK.....", ".....KWWWK....", "....KWWKWWK...", ".....KWWWK....", "......KKK.....", "..............", "..KKK....KKK..", ".KWWWK..KWWWK.", "KWWKWWKKWWKWWK", ".KWWWK..KWWWK.", "..KKK....KKK..", "..............", ".PPPPPPPPPPPP."}};
	private static final String[][] JOKES = {
		{"ME: I WON'T MOVE", "ALSO ME:"}, {"POV: YOU HAD", "ONE JOB"}, {"SKILL ISSUE", "HONESTLY"}, {"NOBODY:", "YOU: *moves*"}, {"100 BLOCKS?", "IN THIS ECONOMY?"}, {"STILL HERE?", "KEEP DIGGING"},
		{"IT SAID STOP", "IT DID NOT STOP"}, {"THIS IS", "TOTALLY FINE"}, {"CHAT IS", "LAUGHING AT YOU"}, {"RED IS MY", "FAVORITE COLOR"}, {"WHEN THE BLOCK", "HAS TO BE MINED"}, {"PLOT TWIST:", "IT WAS A TRAP"},
		{"MOM SAID IT'S", "MY TURN TO DIG"}, {"BRAIN.EXE HAS", "LEFT THE GAME"}};

	private SecretHud() {}

	private static int shade(char p) {
		return switch (p) { case 'K' -> 0xFF140004; case 'D' -> 0xFF6E0010; case 'R' -> 0xFFC4142A; case 'P' -> 0xFFFF4A5A; default -> 0xFFFFD0D4; };
	}

	/** Under the boards: a steady red world with torn strips. Nothing here blinks: strong red flashes are the riskiest kind. */
	static void under(DrawContext c, TextRenderer font, int w, int h, long time, float partial) {
		if (!Secrets.red()) return;
		int strength = Math.min(0x4C, Secrets.redTicks * 2);
		c.fill(0, 0, w, h, 0xC00010 | strength << 24);
		for (int i = 0; i < 10; i++) { // darker toward the edges
			int e = i * 5, a = strength / 7 << 24;
			c.fill(0, 0, w, 50 - e, a);
			c.fill(0, h - 50 + e, w, h, a);
			c.fill(0, 0, 50 - e, h, a);
			c.fill(w - 50 + e, 0, w, h, a);
		}
		Random r = new Random(time / 10 * 41L);
		float drift = time % 10 + partial;
		for (int i = 0; i < 6; i++) {
			int y = r.nextInt(h), tall = 3 + r.nextInt(10), shift = r.nextInt(60) - 30 + (int) (drift * (r.nextInt(5) - 2));
			c.fill(shift, y, w + shift, y + tall, 0x38FF0022);
			c.fill(-shift, y + 3, w - shift, y + 5 + tall, 0x40200004);
		}
		int[] reds = {0xB0FF1030, 0xB0A00018, 0xB0400008, 0xB0100002, 0xB0FF5A68};
		for (int i = 0; i < 90; i++) {
			double angle = r.nextDouble() * Math.PI * 2, far = 0.33 + r.nextDouble() * 0.32;
			int size = 4 * (1 + r.nextInt(2)), x = (int) (w / 2.0 + Math.cos(angle) * w * far + drift * (r.nextInt(3) - 1)), y = (int) (h / 2.0 + Math.sin(angle) * h * far);
			c.fill(x, y, x + size * (1 + r.nextInt(5)), y + size, reds[r.nextInt(reds.length)]);
		}
	}

	/** Over everything else. */
	static void over(DrawContext c, TextRenderer font, int w, int h, long time, float partial) {
		if (Secrets.red()) {
			popups(c, font, w, h, partial);
			int done = Secrets.BLOCKS - Secrets.redLeft;
			String title = "MINE 100 BLOCKS";
			int bw = 184, x = w / 2 - bw / 2, y = 6;
			Hud.frame(c, x, y, bw, 40, 0xFFE01028);
			Hud.big(c, font, title, w / 2 - font.getWidth("MINE 100 BLOCKS") / 2, y + 9, 1, 0xFFFF8088, true);
			String count = done + "/" + Secrets.BLOCKS;
			c.drawText(font, count, w / 2 - font.getWidth(count) / 2, y + 19, 0xFFFFFFFF, true);
			Hud.blocks(c, x + 12, y + 29, bw - 24, 4, done / (float) Secrets.BLOCKS, 0xFFFF3040);
		}
		Secrets.Secret s = Secrets.now;
		if (s != null) order(c, font, w, h, s, time);
		else if (Secrets.reliefTicks > 0) Hud.huge(c, font, Secrets.relief, Secrets.relief, w, h / 3, 4, 0xFFFFFFFF, 0, 0);
	}

	private static void order(DrawContext c, TextRenderer font, int w, int h, Secrets.Secret s, long time) {
		c.fill(0, 0, w, h, Math.min(0x60, Secrets.ticks * 8) << 24 | 0x300004);
		Random shake = new Random(time / 2 * 37L);
		int size = Math.max(2, Math.min(9, (w - 60) / font.getWidth(s.title))), tw = font.getWidth(s.title) * size;
		int x = Math.max(12, Math.min(w - tw - 12, Math.round(w * Secrets.spotX) - tw / 2)) + shake.nextInt(5) - 2, y = Math.round(h * Secrets.spotY) + shake.nextInt(3) - 1;
		String shown = Secrets.ticks < 8 ? Hud.broken(s.title, 3) : s.title;
		Hud.big(c, font, shown, x - size / 2 - 1, y, size, 0xFF5A0010, false);
		Hud.big(c, font, shown, x + size / 2 + 1, y, size, 0xFFFF8A94, false);
		Hud.big(c, font, shown, x, y, size, 0xFFFF1028, false);
		int cy = y + size * 8 + 6, center = x + tw / 2;
		c.drawText(font, s.order, center - font.getWidth(s.order) / 2, cy, 0xFFFFFFFF, true);
		Hud.blocks(c, center - 75, cy + 13, 150, 5, Secrets.progress, 0xFFFF8A94);
		int left = s.grace + s.length - Secrets.ticks;
		String secs = Secrets.ticks <= s.grace ? "Get ready..." : (left + 19) / 20 + "s";
		c.drawText(font, secs, center - font.getWidth(secs) / 2, cy + 22, 0xFFFF8A94, true);
	}

	/** Red windows that pop open around the edges, so you can still see what you are mining. */
	private static void popups(DrawContext c, TextRenderer font, int w, int h, float partial) {
		int slots = 6, life = 130;
		for (int slot = 0; slot < slots; slot++) {
			int t = Secrets.redTicks - 25 - slot * life / slots;
			if (t < 0 || (slot % 2 == 1 && Hud.boardUp())) continue; // never cover the numbers people have to type
			Random r = new Random((t / life) * 7919L + slot * 104729L + 11);
			float age = t % life + partial;
			int count = t / life * slots + slot; // every window is a different one
			String[] picture = PICTURES[count % PICTURES.length], joke = JOKES[count * 5 % JOKES.length];
			int px = 2 + r.nextInt(2), pw = picture[0].length() * px;
			int ww = Math.max(pw, Math.max(font.getWidth(joke[0]), font.getWidth(joke[1]))) + 14, wh = picture.length * px + 40;
			boolean left = slot % 2 == 0;
			int room = Math.max(1, (int) (w * 0.34) - ww), x = left ? 4 + r.nextInt(room) : w - ww - 4 - r.nextInt(room);
			int y = Math.max(48, Math.min(h - wh - 26, 48 + (slot / 2) * (h - 74) / 3 + r.nextInt(24) - 12));
			float open = Math.min(1, age / 6), shut = Math.min(1, (life - age) / 5), scale = Math.max(0.05f, open * (2 - open) * shut);
			c.getMatrices().pushMatrix();
			c.getMatrices().translate(x + ww / 2f, y + wh / 2f);
			c.getMatrices().scale(scale * 0.8f, scale * 0.8f);
			c.getMatrices().translate(-ww / 2f, -wh / 2f);
			Hud.bevel(c, 0, 0, ww, wh, 0xFF7A0A18);
			c.fill(2, 2, ww - 2, 12, 0xFF2A0006);
			c.drawText(font, "meme.exe", 5, 3, 0xFFFF8A94, false);
			c.drawText(font, "x", ww - 10, 3, 0xFFFFFFFF, false);
			c.drawText(font, joke[0], ww / 2 - font.getWidth(joke[0]) / 2, 15, 0xFFFFFFFF, true);
			int ox = ww / 2 - pw / 2, oy = 26 + (int) (Math.sin(age * 0.25) * 1.5);
			for (int row = 0; row < picture.length; row++) for (int i = 0; i < picture[row].length(); i++) {
				char p = picture[row].charAt(i);
				if (p != '.') c.fill(ox + i * px, oy + row * px, ox + i * px + px, oy + row * px + px, shade(p));
			}
			c.drawText(font, joke[1], ww / 2 - font.getWidth(joke[1]) / 2, wh - 12, 0xFFFFFFFF, true);
			c.getMatrices().popMatrix();
		}
	}
}
