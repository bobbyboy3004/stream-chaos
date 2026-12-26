package com.bobbyboy.streamchaos.events;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** One thing chat can vote for. Client events only touch the streamer's screen and controls, so they work on any server. */
public final class ChaosEvent {
	public final String id, name, blurb;
	public final int ticks;
	public final boolean client;
	Consumer<Srv> start = s -> {}, stop = s -> {};
	BiConsumer<Srv, Integer> tick = (s, t) -> {};
	boolean needsMonsters, overworldOnly;

	ChaosEvent(String id, String name, String blurb, int seconds, boolean client) {
		this.id = id;
		this.name = name;
		this.blurb = blurb;
		this.ticks = seconds * 20;
		this.client = client;
	}

	ChaosEvent start(Consumer<Srv> c) { start = c; return this; }
	ChaosEvent tick(BiConsumer<Srv, Integer> c) { tick = c; return this; }
	ChaosEvent stop(Consumer<Srv> c) { stop = c; return this; }
	ChaosEvent monsters() { needsMonsters = true; return this; }
	ChaosEvent overworld() { overworldOnly = true; return this; }

	/** Client events never use the server helper, so it is null for them. */
	public void begin(Srv s) { start.accept(s); }
	public void run(Srv s, int t) { tick.accept(s, t); }
	public void end(Srv s) { stop.accept(s); }
	public boolean needsMonsters() { return needsMonsters; }
	public boolean overworldOnly() { return overworldOnly; }
}
