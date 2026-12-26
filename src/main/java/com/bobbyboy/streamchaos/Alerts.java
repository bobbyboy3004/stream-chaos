package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.chat.Alert;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;

/** Decides which donation and follow cards are on screen, and for how long. */
public final class Alerts {
	/** One card. Its timer only runs while it is on screen, so nobody's donation gets skipped. */
	public static final class Card {
		public final Alert alert;
		public final int total;
		public final List<String> lines;
		public int left;
		public float slide;
		/** Ticks left in the middle of the screen, for donations of $10 or more. */
		public int middle;
		/** 1 in the middle, 0 in the corner. */
		public float big;
		Card(Alert alert, int ticks, List<String> lines) { this.alert = alert; this.total = this.left = ticks; this.lines = lines; }
		public int height() { return 36 + lines.size() * 10 + (alert.kind() == Alert.Kind.DONATION ? 8 : 0); }
	}

	public static final int WIDTH = 190, MIDDLE = 100;
	public static final double MIDDLE_USD = 10;
	private static final int FOLLOW_SECONDS = 8, GAP = 7;
	/** Dollars and seconds. In between, the time grows smoothly. */
	private static final double[][] TIMES = {{1, 20}, {5, 30}, {10, 40}, {20, 60}, {50, 90}, {100, 120}, {500, 300}};

	private static final Queue<Alert> INBOX = new ConcurrentLinkedQueue<>();
	private static final Deque<Alert> DONATIONS = new ArrayDeque<>(), FOLLOWS = new ArrayDeque<>();
	public static final List<Card> SHOWN = new ArrayList<>();
	private static final Map<String, Object[]> SEEN = new HashMap<>();

	private Alerts() {}

	/** Safe to call from any thread. */
	public static void add(Alert a) { if (INBOX.size() < 500) INBOX.add(a); }

	/** The cheapest donation stays 20 seconds, and bigger ones stay longer, up to 5 minutes. */
	public static int seconds(double usd) {
		if (!(usd > TIMES[0][0])) return (int) TIMES[0][1];
		for (int i = 1; i < TIMES.length; i++)
			if (usd <= TIMES[i][0]) {
				double part = (usd - TIMES[i - 1][0]) / (TIMES[i][0] - TIMES[i - 1][0]);
				return (int) Math.round(TIMES[i - 1][1] + part * (TIMES[i][1] - TIMES[i - 1][1]));
			}
		return (int) TIMES[TIMES.length - 1][1];
	}

	public static void clear() {
		INBOX.clear();
		DONATIONS.clear();
		FOLLOWS.clear();
		SHOWN.clear();
	}

	/** Twitch and Streamlabs can both report the same cheer. Only the first report counts. */
	static boolean duplicate(Alert a, String via, long now) {
		SEEN.values().removeIf(v -> now - (long) v[1] > 60_000);
		String key = a.kind() + "|" + a.user().toLowerCase(Locale.ROOT) + "|" + Math.round(a.usd() * 100);
		Object[] old = SEEN.get(key);
		if (old != null && !old[0].equals(via)) { SEEN.remove(key); return true; }
		SEEN.put(key, new Object[] {via, now});
		return false;
	}

	/** Called by the chat readers. */
	public static synchronized void report(Alert a, String via) { if (!duplicate(a, via, System.currentTimeMillis())) add(a); }

	public static void tick(MinecraftClient client, ChaosConfig config) {
		for (Alert a; (a = INBOX.poll()) != null;) {
			if (a.kind() == Alert.Kind.DONATION) StreamChaos.ENGINE.donated(a);
			if (a.kind() == Alert.Kind.DONATION ? config.donations : config.follows) (a.kind() == Alert.Kind.DONATION ? DONATIONS : FOLLOWS).addLast(a);
		}
		for (Card c : SHOWN) {
			if (c.middle > 0) c.middle--; else c.left--;
			c.big += ((c.middle > 0 ? 1 : 0) - c.big) * 0.2f;
			c.slide += ((c.left > 10 ? 1 : 0) - c.slide) * 0.28f;
		}
		SHOWN.removeIf(c -> c.left <= 0);

		int used = 0;
		boolean following = false;
		for (Card c : SHOWN) {
			if (c.alert.kind() == Alert.Kind.FOLLOW) following = true;
			else used += c.height() + GAP;
		}
		float size = config.cardSize / 100f;
		if (!DONATIONS.isEmpty() && SHOWN.size() < config.maxCards && SHOWN.stream().noneMatch(c -> c.middle > 0)) {
			Card next = card(client.textRenderer, DONATIONS.peekFirst(), seconds(DONATIONS.peekFirst().usd()) * 20);
			// Leaves room for a follow card and your hotbar
			if (used == 0 || (used + next.height()) * size < client.getWindow().getScaledHeight() - 70) {
				DONATIONS.removeFirst();
				int at = 0;
				while (at < SHOWN.size() && SHOWN.get(at).alert.kind() == Alert.Kind.DONATION) at++;
				if (next.alert.usd() >= MIDDLE_USD) {
					next.middle = MIDDLE;
					next.big = next.slide = 1;
				}
				SHOWN.add(at, next);
				Engine.sound(client, "entity.player.levelup", 1);
			}
		}
		while (FOLLOWS.size() > 30) FOLLOWS.removeFirst();
		if (!FOLLOWS.isEmpty() && !following && SHOWN.size() < config.maxCards) { // a crowd of new followers goes by faster
			SHOWN.add(card(client.textRenderer, FOLLOWS.removeFirst(), (FOLLOWS.size() > 3 ? 3 : FOLLOW_SECONDS) * 20));
			Engine.sound(client, "entity.experience_orb.pickup", 1);
		}
	}

	private static Card card(TextRenderer font, Alert a, int ticks) { return new Card(a, ticks, wrap(font, a.message(), WIDTH - 24, 5)); }

	static List<String> wrap(TextRenderer font, String text, int width, int most) {
		List<String> lines = new ArrayList<>();
		String line = "";
		for (String word : text.split(" ")) {
			if (word.isEmpty()) continue;
			while (font.getWidth(word) > width) { // one giant word, like AAAAAAAA
				if (!line.isEmpty()) { lines.add(line); line = ""; }
				String part = font.trimToWidth(word, width);
				if (part.isEmpty()) break;
				lines.add(part);
				word = word.substring(part.length());
			}
			String longer = line.isEmpty() ? word : line + " " + word;
			if (font.getWidth(longer) <= width) line = longer;
			else { lines.add(line); line = word; }
		}
		if (!line.isEmpty()) lines.add(line);
		if (lines.size() > most) {
			lines = new ArrayList<>(lines.subList(0, most));
			lines.set(most - 1, font.trimToWidth(lines.get(most - 1), width - 8) + "...");
		}
		return lines;
	}
}
