package com.bobbyboy.streamchaos;

import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.network.ClientPlayerEntity;

/** The big one: chat plays the game. Chat only ever gets WASD, Space and looking around. */
public final class TakeControl {
	public enum Move {
		FORWARD("FORWARD"), LEFT("LEFT"), BACK("BACK"), RIGHT("RIGHT"), JUMP("JUMP"),
		LOOK_LEFT("LOOK LEFT"), LOOK_RIGHT("LOOK RIGHT"), LOOK_UP("LOOK UP"), LOOK_DOWN("LOOK DOWN"), TURN_AROUND("TURN AROUND");
		public final String label;
		Move(String label) { this.label = label; }
	}

	/** A few seconds to get ready, then 45 seconds of chat being in charge. */
	public static final int INTRO = 160, LENGTH = 45 * 20;
	private static final int HOLD = 24, HOP = 5;
	private static final double DEGREES_PER_SECOND = 130;
	private static final Set<String> LOOK = Set.of("look", "looks", "turn", "camera", "aim", "face", "spin");
	private static final Set<String> GO = Set.of("move", "walk", "go", "run", "step");
	private static final Pattern NOT = Pattern.compile("\\b(don'?t|do not|stop|never|no)\\b");

	public static volatile boolean active;
	public static int ticks, commands;
	public static final Deque<String> LATEST = new ArrayDeque<>();
	private static final int[] held = new int[5]; // ticks left for each of the first five moves
	private static double turn, tilt;             // degrees chat still wants to look
	private static long lastFrame;
	private static boolean chatIsLooking;

	private TakeControl() {}

	public static void start() {
		stop();
		active = true;
	}

	public static void stop() {
		active = false;
		ticks = commands = 0;
		LATEST.clear();
		Arrays.fill(held, 0);
		turn = tilt = 0;
		lastFrame = 0;
	}

	public static boolean inCharge() { return active && ticks >= INTRO; }
	/** Your own mouse stops working while chat is in charge. */
	public static boolean blocksMouse() { return inCharge() && !chatIsLooking; }
	public static boolean pressed(Move m) {
		return switch (m) {
			case LOOK_LEFT -> turn < -1;
			case LOOK_RIGHT -> turn > 1;
			case LOOK_UP -> tilt < -1;
			case LOOK_DOWN -> tilt > 1;
			case TURN_AROUND -> Math.abs(turn) > 90;
			default -> held[m.ordinal()] > 0;
		};
	}

	/** Turns things like "w", "walk forwards", "look left" or "go right and jump" into moves. */
	public static List<Move> parse(String message) {
		String text = message.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replaceAll("[^a-z' ]", " ").trim();
		if (text.isEmpty() || NOT.matcher(text).find()) return List.of();
		String keys = text.replace(" ", "");
		if (keys.matches("w+")) return List.of(Move.FORWARD);
		if (keys.matches("a+")) return List.of(Move.LEFT);
		if (keys.matches("s+")) return List.of(Move.BACK);
		if (keys.matches("d+")) return List.of(Move.RIGHT);
		String[] words = text.split("\\s+");
		if (words.length > 6) return List.of(); // people just talking
		Set<Move> out = new LinkedHashSet<>();
		boolean look = false, go = false, found = false;
		for (String w : words) {
			if (LOOK.contains(w)) { look = true; go = false; continue; }
			if (GO.contains(w)) { go = true; look = false; continue; }
			Move m = switch (w) {
				case "forward", "forwards", "foward", "fowards", "ahead", "straight" -> Move.FORWARD;
				case "back", "backward", "backwards" -> look ? Move.TURN_AROUND : Move.BACK;
				case "left" -> look ? Move.LOOK_LEFT : Move.LEFT;
				case "right" -> look ? Move.LOOK_RIGHT : Move.RIGHT;
				case "up" -> go ? null : Move.LOOK_UP;
				case "down" -> go ? null : Move.LOOK_DOWN;
				case "around", "behind" -> look ? Move.TURN_AROUND : null;
				case "jump", "jumps", "jumping", "space", "spacebar", "hop" -> Move.JUMP;
				default -> null;
			};
			if (m != null) { out.add(m); found = true; }
		}
		if (!found && go && words.length <= 2) out.add(Move.FORWARD); // just "walk" or "move"
		// Long messages need a clear command word, so "im right here" does nothing
		if (words.length > 2 && !look && !go && !out.contains(Move.JUMP)) return List.of();
		return List.copyOf(out);
	}

	/** The newest command wins, so "left" cancels "right". */
	public static void command(String message) {
		if (!inCharge()) return;
		for (Move m : parse(message)) {
			commands++;
			LATEST.addFirst(m.label);
			while (LATEST.size() > 3) LATEST.removeLast();
			switch (m) {
				case FORWARD, BACK, LEFT, RIGHT -> {
					held[m.ordinal()] = HOLD;
					held[(m.ordinal() + 2) % 4] = 0; // the opposite key
				}
				case JUMP -> held[Move.JUMP.ordinal()] = HOP;
				case LOOK_LEFT -> turn = Math.max(-120, Math.min(turn, 0) - 40);
				case LOOK_RIGHT -> turn = Math.min(120, Math.max(turn, 0) + 40);
				case LOOK_UP -> tilt = Math.max(-60, Math.min(tilt, 0) - 25);
				case LOOK_DOWN -> tilt = Math.min(60, Math.max(tilt, 0) + 25);
				case TURN_AROUND -> turn = 180;
			}
		}
	}

	public static void tick() {
		if (!active) return;
		ticks++;
		for (int i = 0; i < held.length; i++) if (held[i] > 0) held[i]--;
	}

	/** Runs every frame so the camera glides instead of jerking. */
	public static void frame(ClientPlayerEntity player, boolean paused) {
		long now = System.nanoTime();
		double seconds = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1e9);
		lastFrame = now;
		if (ClientFx.spin && !paused && player != null) player.changeLookDirection(70 * (1 + ClientFx.level) * seconds / 0.15, 0);
		if (!inCharge() || paused || player == null || (turn == 0 && tilt == 0)) return;
		double most = DEGREES_PER_SECOND * seconds;
		double x = Math.max(-most, Math.min(most, turn)), y = Math.max(-most, Math.min(most, tilt));
		turn -= x;
		tilt -= y;
		chatIsLooking = true;
		try {
			player.changeLookDirection(x / 0.15, y / 0.15); // the game multiplies this by 0.15
		} finally {
			chatIsLooking = false;
		}
	}
}
