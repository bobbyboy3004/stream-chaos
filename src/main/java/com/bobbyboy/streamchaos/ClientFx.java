package com.bobbyboy.streamchaos;

/** Switches read by the HUD, the mixins and the client tick. Volatile because the built-in server runs on its own thread. */
public final class ClientFx {
	public static volatile boolean ice, slowMouse, flipMouse, jumping, glitch, blurry, tunnel, noises, disco;
	public static volatile String letter = "";
	public static volatile int letterTicks;

	private ClientFx() {}

	public static double lookScale() {
		if (TakeControl.blocksMouse()) return 0;
		double scale = slowMouse ? 0.12 : 1;
		return flipMouse ? -scale : scale;
	}

	public static void reset() {
		ice = slowMouse = flipMouse = jumping = glitch = blurry = tunnel = noises = disco = false;
		letter = "";
		letterTicks = 0;
		TakeControl.stop();
	}
}
