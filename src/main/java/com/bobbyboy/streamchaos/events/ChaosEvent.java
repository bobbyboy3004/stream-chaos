package com.bobbyboy.streamchaos.events;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** One thing chat can vote for. Client events only touch the streamer's screen and controls. */
public final class ChaosEvent {
	public final String id, name, blurb;
	public final int ticks;
	public final boolean client;
	Consumer<Srv> start = s -> {}, stop = s -> {};
	BiConsumer<Srv, Integer> tick = (s, t) -> {};
	private boolean needsMonsters, overworldOnly, guests, sameLength;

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
	/** In super chaos this event also brings monsters, because it isn't scary enough by itself. */
	ChaosEvent guests() { guests = true; return this; }
	ChaosEvent sameLength() { sameLength = true; return this; }

	/** Harder levels last longer. */
	public int length(int level) { return sameLength ? ticks : ticks * (2 + level) / 2; }

	/** Client events never use the server helper, so it is null for them. */
	public void begin(Srv s) {
		start.accept(s);
		if (guests && s != null && s.level > 0) Events.uninvitedGuests(s);
	}
	public void run(Srv s, int t) { tick.accept(s, t); }
	public void end(Srv s) { stop.accept(s); }
	private static final java.util.Set<String> FLASHY = java.util.Set.of("glitch", "disco", "disco_floor", "old_tv", "boo", "lightning", "storm", "fireworks", "tnt", "tnt_rain", "fireballs", "kaboom", "fast_time");
	/** Can't happen while "Less flashing" is on. */
	public boolean flashy() { return FLASHY.contains(id); }
	public boolean needsMonsters() { return needsMonsters; }
	public boolean overworldOnly() { return overworldOnly; }
}
