package com.bobbyboy.streamchaos;

import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;

/** Ten secret events nobody votes for. Each one gives an order. Disobey, and everything turns red until you mine 100 blocks. */
public final class Secrets {
	/** grace is how long you get to react, length is how long it lasts after that, both in ticks. */
	public enum Secret {
		STOP("STOP", "Don't move.", 30, 100),
		LOOK_UP("LOOK UP", "Something is above you.", 0, 110),
		JUMP("JUMP", "10 times. Now.", 0, 200),
		RUN("RUN", "It's right behind you.", 0, 220),
		HIDE("HIDE", "Sneak. It's listening.", 40, 110),
		DONT_LOOK_AWAY("DON'T LOOK AWAY", "Keep your eyes still.", 30, 120),
		LET_GO("LET GO", "Empty your hand.", 0, 160),
		SPIN("SPIN", "4 times around.", 0, 220),
		DIG("DIG", "Break 5 blocks.", 0, 320),
		KEEP_MOVING("KEEP MOVING", "Don't you dare stop.", 40, 160);

		public final String title, order;
		public final int grace, length;
		Secret(String title, String order, int grace, int length) { this.title = title; this.order = order; this.grace = grace; this.length = length; }
	}

	public static final int BLOCKS = 100;
	private static final int MINUTE = 1200;
	private static final Random RANDOM = new Random();

	/** The order on screen right now, or null. */
	public static Secret now;
	public static int ticks;
	/** 0 to 1, for the orders that count something. */
	public static float progress;
	/** Blocks left to mine. Above 0 means everything is red. */
	public static int redLeft;
	public static int redTicks;
	/** Shows "GOOD." or "YOU ESCAPED" for a moment. */
	public static String relief = "";
	public static int reliefTicks;
	public static float spotX, spotY;

	private static int minute, still;
	private static Secret waiting, last;
	private static double amount, lastX, lastZ;
	private static float lastYaw, lastPitch;
	private static boolean wasOnGround, resumed;

	private Secrets() {}

	public static boolean red() { return redLeft > 0; }
	public static boolean busy() { return now != null; }

	/** Leaving the world. The red stays saved, so quitting is not a way out. */
	public static void leave() {
		now = waiting = null;
		redLeft = reliefTicks = minute = 0;
		resumed = false;
	}

	/** The panic button. */
	public static void cancel() {
		now = waiting = null;
		redLeft = reliefTicks = 0;
		save();
	}

	private static void save() {
		StreamChaos.CONFIG.redLeft = redLeft;
		StreamChaos.save();
	}

	/** Every minute there is a chance for STOP, and the same chance for one of the other nine. */
	public static void tick(MinecraftClient client, boolean streaming, boolean calm) {
		ClientPlayerEntity player = client.player;
		if (!resumed) {
			resumed = true;
			redLeft = Math.max(0, Math.min(BLOCKS, StreamChaos.CONFIG.redLeft));
			redTicks = 0;
		}
		if (reliefTicks > 0) reliefTicks--;
		if (red()) {
			redTicks++;
			if (redTicks % 50 == 1) Engine.sound(client, "entity.warden.heartbeat", 0.7f);
			return;
		}
		if (now != null) { play(client, player); return; }
		if (streaming && ++minute >= MINUTE) {
			minute = 0;
			int chance = StreamChaos.CONFIG.secretChance;
			if (RANDOM.nextInt(100) < chance) waiting = Secret.STOP;
			else if (RANDOM.nextInt(100) < chance) waiting = other();
		}
		// Only when it's fair: standing on the ground, no menu open, and no other event messing with you
		if (waiting != null && calm && player.isAlive() && player.isOnGround() && !player.hasVehicle() && !player.isTouchingWater() && client.currentScreen == null) begin(client, waiting);
	}

	private static Secret other() {
		Secret s;
		do s = Secret.values()[1 + RANDOM.nextInt(Secret.values().length - 1)]; while (s == last);
		return s;
	}

	public static void tryOne(MinecraftClient client) {
		if (client.player != null && !red()) begin(client, RANDOM.nextInt(4) == 0 ? Secret.STOP : other());
	}

	public static void begin(MinecraftClient client, Secret s) {
		ClientPlayerEntity p = client.player;
		now = last = s;
		waiting = null;
		ticks = still = 0;
		progress = 0;
		amount = 0;
		spotX = 0.35f + RANDOM.nextFloat() * 0.3f;
		spotY = 0.28f + RANDOM.nextFloat() * 0.2f;
		remember(p);
		Engine.sound(client, "entity.warden.sonic_boom", 0.6f);
		Engine.sound(client, "entity.enderman.stare", 0.6f);
	}

	private static void remember(ClientPlayerEntity p) {
		lastX = p.getX();
		lastZ = p.getZ();
		lastYaw = p.getYaw();
		lastPitch = p.getPitch();
		wasOnGround = p.isOnGround();
	}

	private static void play(MinecraftClient client, ClientPlayerEntity p) {
		if (!p.isAlive()) { now = null; return; } // you had enough trouble
		ticks++;
		double walked = Math.hypot(p.getX() - lastX, p.getZ() - lastZ), turned = Math.abs(p.getYaw() - lastYaw), tilted = Math.abs(p.getPitch() - lastPitch);
		PlayerInput keys = p.input.playerInput;
		boolean pressing = keys.forward() || keys.backward() || keys.left() || keys.right() || keys.jump();
		boolean ready = ticks > now.grace, over = ticks >= now.grace + now.length, failed = false, won = false;
		switch (now) {
			case STOP -> failed = ready && pressing;
			case LOOK_UP -> { amount = p.getPitch() < -60 ? amount + 1 : 0; won = goal(15); }
			case JUMP -> { if (wasOnGround && !p.isOnGround() && p.getVelocity().y > 0) amount++; won = goal(10); }
			case RUN -> { if (walked < 3) amount += walked; won = goal(32); }
			case HIDE -> failed = ready && !p.isSneaking();
			case DONT_LOOK_AWAY -> { if (ready) amount += turned + tilted; failed = amount > 15; }
			case LET_GO -> { amount = p.getMainHandStack().isEmpty() ? amount + 1 : 0; won = goal(10); }
			case SPIN -> { amount += turned; won = goal(1440); }
			case DIG -> won = goal(5); // counted in mined()
			case KEEP_MOVING -> { still = walked < 0.04 ? still + 1 : 0; failed = ready && still > 10; }
		}
		remember(p);
		boolean survive = now == Secret.STOP || now == Secret.HIDE || now == Secret.DONT_LOOK_AWAY || now == Secret.KEEP_MOVING;
		if (survive) progress = ready ? (ticks - now.grace) / (float) now.length : 0;
		if (over) { won = survive && !failed; failed = !won; }
		if (failed) takeOver(client);
		else if (won) {
			now = null;
			relief = "GOOD.";
			reliefTicks = 50;
			Engine.sound(client, "entity.experience_orb.pickup", 0.6f);
		}
	}

	private static boolean goal(double wanted) {
		progress = (float) Math.min(1, amount / wanted);
		return amount >= wanted;
	}

	public static void takeOver(MinecraftClient client) {
		now = null;
		redLeft = BLOCKS;
		redTicks = 0;
		save();
		Engine.sound(client, "entity.wither.spawn", 0.6f);
		Engine.sound(client, "entity.elder_guardian.curse", 0.7f);
	}

	/** Called for every block the player breaks. */
	public static void mined(MinecraftClient client) {
		if (now == Secret.DIG) amount++;
		if (!red()) return;
		redLeft--;
		if (redLeft == 0) {
			relief = "YOU ESCAPED";
			reliefTicks = 90;
			Engine.sound(client, "ui.toast.challenge_complete", 1);
			save();
		} else if (redLeft % 10 == 0) {
			Engine.sound(client, "block.note_block.pling", 2 - redLeft / 80f);
			save();
		}
	}
}
