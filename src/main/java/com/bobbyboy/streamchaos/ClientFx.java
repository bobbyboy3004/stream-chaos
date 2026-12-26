package com.bobbyboy.streamchaos;

/** Switches read by the HUD, the mixins and the client tick. Volatile because the built-in server runs on its own thread. */
public final class ClientFx {
	public static volatile boolean ice, slowMouse, flipMouse, jumping, glitch, blurry, tunnel, noises, disco;
	public static volatile boolean backwards, running, sneaking, wobble, spin, hotbar;
	public static volatile boolean ads, censored, oldTv, movie, battery, boo, fakeDeath, snow, wChat;
	/** Ticks left on the countdown to nothing. */
	public static volatile int countdown;
	/** 0 is normal, 1 is super chaos, 2 is donate chaos. Makes the screen and control events worse. */
	public static volatile int level;
	public static volatile String letter = "";
	public static volatile int letterTicks;

	private ClientFx() {}

	public static double lookScale() {
		if (TakeControl.blocksMouse()) return 0;
		double scale = slowMouse ? 0.12 / (1 + level) : 1;
		return flipMouse ? -scale * (1 + level) : scale;
	}

	public static boolean changesKeys() { return backwards || running || sneaking || wobble; }

	public static void reset() {
		ice = slowMouse = flipMouse = jumping = glitch = blurry = tunnel = noises = disco = false;
		backwards = running = sneaking = wobble = spin = hotbar = false;
		ads = censored = oldTv = movie = battery = boo = fakeDeath = snow = wChat = false;
		countdown = level = 0;
		letter = "";
		letterTicks = 0;
		TakeControl.stop();
	}
}
