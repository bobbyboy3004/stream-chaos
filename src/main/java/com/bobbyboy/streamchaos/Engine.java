package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.chat.Alert;
import com.bobbyboy.streamchaos.chat.ChatSource;
import com.bobbyboy.streamchaos.chat.Platform;
import com.bobbyboy.streamchaos.chat.StreamlabsAlerts;
import com.bobbyboy.streamchaos.events.ChaosEvent;
import com.bobbyboy.streamchaos.events.Events;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;

/** Connects to chat, runs the votes, and starts whatever wins. Everything except onChat is on the client thread. */
public final class Engine implements ChatSource.Listener {
	/** SUPER_INTRO is the black screen before super chaos. In DONOR_PICK and DONOR_CHAOS only the donor's messages count. */
	public enum Phase { OFF, BREAK, VOTING, ROULETTE, RESULT, SUPER_INTRO, DONOR_PICK, DONOR_CHAOS }
	/** An event that is going on and how many ticks it has left. */
	public record Timer(ChaosEvent event, int left, int total) {}
	private record Msg(Platform platform, String user, String name, String text) {}

	public static final int SUPER_ROUNDS = 5, INTRO = 170, CHAOS_LENGTH = 120 * 20;
	public static final double PICK_USD = 100, CHAOS_USD = 500;
	private static final int PICK_LENGTH = 30 * 20, CHAOS_GAP = 6 * 20, CHAOS_SILENCE = 30 * 20;
	private static final String[] FAKE_ORDERS = {"w", "walk forwards", "w", "a", "d", "s", "jump", "space", "look left", "look right", "look up", "look down", "turn around"};

	private final ChaosConfig config;
	private final Map<Platform, ChatSource> sources = new EnumMap<>(Platform.class);
	private final Queue<Msg> inbox = new ConcurrentLinkedQueue<>();
	private final Queue<String> orders = new ConcurrentLinkedQueue<>();
	private final Deque<String> recent = new ArrayDeque<>();
	private final Deque<Alert> donors = new ArrayDeque<>();
	private final Map<ChaosEvent, int[]> clientRunning = new LinkedHashMap<>(); // {ticks done, ticks in total}
	private final Random random = new Random();
	private StreamlabsAlerts streamlabs;
	private boolean connected, toldAboutServers, superNext;
	private volatile boolean everyMessage;
	private int gap, silence;

	public boolean testMode;
	public Phase phase = Phase.OFF;
	public List<ChaosEvent> options = List.of();
	public VoteRound round = new VoteRound(4);
	public int ticks, phaseLength, winner;
	/** True when the board has the extra Random row. Its place is right after the real options. */
	public boolean randomRow;
	/** Which row the roulette is on, and whether it has landed. */
	public int spinAt;
	public boolean landed;
	private int spinStep, spinSteps, spinWait;
	/** Rounds of super chaos left, counting the one being voted on. */
	public int superLeft;
	/** Who is choosing right now, and what they chose last. */
	public Alert donor;
	public String lastPick = "";
	/** A short message in big letters, like "SUPER CHAOS IS OVER". */
	public String banner = "";
	public int bannerTicks;

	public Engine(ChaosConfig config) { this.config = config; }

	@Override public void onChat(Platform platform, String user, String name, String message) {
		if (TakeControl.active && orders.size() < 500 && message.length() < 60) orders.add(message);
		if (inbox.size() < 5000 && message.length() < 120 && (everyMessage || VoteRound.parse(message) >= 0)) inbox.add(new Msg(platform, user, name, message));
	}

	@Override public void onAlert(Alert alert, String via) { Alerts.report(alert, via); }

	/** Only after they agreed to the warning, and only in their own world. */
	public static boolean allowed(Minecraft client) { return StreamChaos.CONFIG.agreed && ownWorld(client); }

	/** Your own world, with or without friends in it, or a friend's LAN world. Never a server. */
	private static boolean ownWorld(Minecraft client) {
		return client.getSingleplayerServer() != null || (client.getCurrentServer() != null && client.getCurrentServer().isLan());
	}

	/** Call after any platform, username or key change. */
	public void reconnect() {
		disconnect();
		if (!allowed(Minecraft.getInstance())) return;
		for (Platform p : Platform.values())
			if (config.on(p) && !config.user(p).isEmpty()) {
				ChatSource s = ChatSource.create(p, config.user(p), config.tiktokKey, this);
				sources.put(p, s);
				s.start();
			}
		if (!config.streamlabsKey.isEmpty()) {
			streamlabs = new StreamlabsAlerts(config.streamlabsKey, this);
			streamlabs.start();
		}
		connected = true;
	}

	private void disconnect() {
		sources.values().forEach(ChatSource::close);
		sources.clear();
		if (streamlabs != null) streamlabs.close();
		streamlabs = null;
		inbox.clear();
		connected = false;
	}

	public String status(Platform p) {
		if (!config.on(p)) return "";
		if (config.user(p).isEmpty()) return "Enter your username";
		ChatSource s = sources.get(p);
		return s == null ? "Join your world first" : s.status();
	}

	public String streamlabsStatus() { return streamlabs == null ? "Join your world first" : streamlabs.status(); }
	public boolean live(Platform p) { return sources.containsKey(p) && sources.get(p).isLive(); }
	public boolean superChaos() { return superLeft > 0; }

	private boolean shouldRun() {
		if (testMode) return true;
		return switch (config.mode) {
			case OFF -> false;
			case ALWAYS -> !sources.isEmpty();
			case AUTO -> sources.values().stream().anyMatch(ChatSource::isLive);
		};
	}

	public void tick(Minecraft client) {
		boolean inWorld = client.level != null && client.player != null;
		if (!inWorld) toldAboutServers = false;
		if (!inWorld || !allowed(client)) {
			if (inWorld && !ownWorld(client) && !toldAboutServers && !config.platforms.isEmpty()) {
				Compat.tell(client.player, Component.literal("[Stream Chaos] This mod is off on servers. It works in singleplayer and in worlds you open to friends."));
				toldAboutServers = true;
			}
			Alerts.clear();
			if (connected) disconnect();
			if (phase != Phase.OFF || !clientRunning.isEmpty()) stopClientEvents();
			calm();
			donors.clear();
			ClientFx.reset();
			Secrets.leave();
			testMode = false;
			return;
		}
		if (!connected) reconnect();
		if (client.isPaused()) { inbox.clear(); return; }
		Alerts.tick(client, config);
		tickClientEvents();
		takeOrders();
		if (bannerTicks > 0) bannerTicks--;
		Secrets.tick(client, shouldRun(), (phase == Phase.OFF || phase == Phase.BREAK) && !superNext && !busy() && donors.isEmpty());
		if (Secrets.busy()) { inbox.clear(); return; } // votes wait until the order is over

		// These finish even if the stream goes offline in the middle
		ticks++;
		switch (phase) {
			case ROULETTE -> { inbox.clear(); spin(client); return; }
			case RESULT -> { inbox.clear(); if (ticks >= phaseLength) afterResult(); return; }
			case SUPER_INTRO -> {
				inbox.clear();
				if (ticks == 60) sound(client, "entity.ender_dragon.growl", 0.7f);
				if (ticks >= phaseLength) { superLeft = SUPER_ROUNDS; beginVote(client); }
				return;
			}
			case DONOR_PICK -> { donorPick(client); return; }
			case DONOR_CHAOS -> { donorChaos(client); return; }
			default -> { }
		}
		if (!donors.isEmpty() && phase != Phase.VOTING && !TakeControl.active) { beginDonor(client, donors.removeFirst()); return; }
		if (!shouldRun()) { calm(); inbox.clear(); return; }
		if (phase == Phase.OFF) go(Phase.BREAK, testMode ? 40 : 200); // a quick first vote when the stream starts
		if (phase == Phase.BREAK) {
			inbox.clear();
			if (superNext) { if (!busy() || ticks > 1200) startSuper(); }
			else if (ticks >= phaseLength && !TakeControl.active) beginVote(client);
		} else if (phase == Phase.VOTING) {
			for (Msg m; (m = inbox.poll()) != null;) round.vote(m.platform + ":" + m.user, m.text);
			if (testMode && random.nextInt(8) == 0) round.vote("test" + random.nextInt(400), String.valueOf(round.code((int) Math.min(options.size() - (randomRow ? 0 : 1), Math.abs(random.nextGaussian()) * 1.8))));
			int left = phaseLength - ticks;
			if (left > 0 && left <= 100 && left % 20 == 0) sound(client, "block.note_block.hat", 1.4f);
			if (left <= 0) finishVote(client);
		}
	}

	private void go(Phase next, int length) {
		phase = next;
		ticks = 0;
		phaseLength = length;
		everyMessage = next == Phase.DONOR_PICK || next == Phase.DONOR_CHAOS;
	}

	/** Back to nothing happening. */
	private void calm() {
		phase = Phase.OFF;
		superLeft = 0;
		superNext = false;
		donor = null;
		everyMessage = false;
	}

	private void say(String text, int length) { banner = text; bannerTicks = length; }
	private boolean busy() { return !clientRunning.isEmpty() || ServerSide.running > 0; }

	// ---------- normal votes ----------

	private List<ChaosEvent> pick(Minecraft client) {
		List<ChaosEvent> pool = new ArrayList<>();
		for (ChaosEvent e : Events.ALL) if (!config.disabledEvents.contains(e.id) && possible(client, e)) pool.add(e);
		List<ChaosEvent> fresh = new ArrayList<>(pool);
		fresh.removeIf(e -> recent.contains(e.id));
		if (fresh.size() >= 4) pool = fresh;
		Collections.shuffle(pool, random);
		return List.copyOf(pool.subList(0, Math.min(4, pool.size())));
	}

	private void offer(List<ChaosEvent> events, boolean withRandom) {
		options = events;
		randomRow = withRandom;
		round = new VoteRound(events.size() + (withRandom ? 1 : 0), random);
		inbox.clear();
	}

	private void beginVote(Minecraft client) {
		List<ChaosEvent> events = pick(client);
		if (events.isEmpty()) { go(Phase.BREAK, 200); return; }
		offer(events, events.size() > 1);
		go(Phase.VOTING, config.voteSeconds * 20);
		sound(client, "block.note_block.pling", superChaos() ? 0.6f : 1.2f);
	}

	private void finishVote(Minecraft client) {
		winner = round.winner(random);
		if (winner == options.size()) startRoulette(random.nextInt(options.size()));
		else chosen(client);
	}

	private void chosen(Minecraft client) {
		reveal(client, superChaos() ? 1 : 0);
		if (!superChaos()) superNext = random.nextInt(100) < config.superChance;
	}

	/** Random won: a light runs down the board, slows down and stops on an event. */
	void startRoulette(int target) {
		spinAt = spinStep = 0;
		spinSteps = options.size() * 4 + target;
		spinWait = 4;
		landed = false;
		go(Phase.ROULETTE, 0);
	}

	private void spin(Minecraft client) {
		if (--spinWait > 0) return;
		if (landed) { winner = spinAt; chosen(client); return; }
		spinStep++;
		spinAt = spinStep % options.size();
		double part = spinStep / (double) spinSteps;
		landed = spinStep >= spinSteps;
		spinWait = landed ? 18 : 4 + (int) Math.round(12 * part * part * part);
		sound(client, "entity.experience_orb.pickup", landed ? 1.6f : 0.7f + 0.6f * (float) part);
		if (landed) sound(client, "entity.player.levelup", 1.4f);
	}

	/** Everything that is going on right now, for the timers in the corner. */
	public List<Timer> timers() {
		List<Timer> all = new ArrayList<>();
		clientRunning.forEach((e, t) -> all.add(new Timer(e, t[1] - t[0], t[1])));
		all.addAll(ServerSide.timers);
		all.removeIf(t -> t.event.id.equals("take_control") || t.event.id.equals("letter_chunk")); // these show their own
		return all;
	}

	private void reveal(Minecraft client, int level) {
		for (ChaosEvent e : options) recent.addLast(e.id);
		while (recent.size() > 24) recent.removeFirst();
		go(Phase.RESULT, 100);
		sound(client, "ui.toast.challenge_complete", level > 0 ? 0.7f : 1.2f);
		trigger(client, options.get(winner), level);
	}

	private void afterResult() {
		if (donor != null) { donor = null; go(Phase.BREAK, 200); return; }
		int rest = testMode ? Math.min(10, config.breakSeconds) : config.breakSeconds;
		if (superChaos()) {
			if (--superLeft == 0) say("SUPER CHAOS IS OVER", 100);
			else rest = Math.min(rest, 15); // no time to relax
		}
		go(Phase.BREAK, rest * 20);
	}

	// ---------- super chaos ----------

	public void startSuper() {
		superNext = false;
		donor = null;
		go(Phase.SUPER_INTRO, INTRO);
		sound(Minecraft.getInstance(), "entity.warden.sonic_boom", 0.5f);
	}

	// ---------- big donations ----------

	/** Called for every donation. $100 picks an event, $500 takes over completely. */
	public void donated(Alert a) {
		if (config.donorEvents && a.usd() >= PICK_USD && donors.size() < 20) donors.addLast(a);
	}

	private void beginDonor(Minecraft client, Alert a) {
		donor = a;
		lastPick = "";
		boolean chaos = a.usd() >= CHAOS_USD;
		inbox.clear();
		if (chaos) {
			gap = silence = 0;
			go(Phase.DONOR_CHAOS, CHAOS_LENGTH);
			say("DONATE CHAOS", 80);
			sound(client, "entity.wither.spawn", 0.8f);
		} else {
			List<ChaosEvent> events = pick(client);
			if (events.isEmpty()) { donor = null; return; }
			offer(events, false);
			go(Phase.DONOR_PICK, PICK_LENGTH);
			sound(client, "ui.toast.challenge_complete", 1);
		}
		inbox.add(new Msg(Platform.TWITCH, a.user(), a.user(), a.message())); // they may have asked for something in the donation itself
	}

	private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", ""); }
	private boolean fromDonor(Msg m) {
		String who = plain(donor.user());
		return !who.isEmpty() && (who.equals(plain(m.name)) || who.equals(plain(m.user)));
	}

	private void donorPick(Minecraft client) {
		int choice = -1;
		for (Msg m; (m = inbox.poll()) != null;) {
			if (!fromDonor(m)) continue;
			int c = round.option(m.text);
			ChaosEvent asked = c < 0 ? Events.find(m.text) : null;
			if (asked != null) c = options.indexOf(asked);
			if (c >= 0) choice = c;
		}
		if (donor.source().equals("Test") && ticks == 80) choice = random.nextInt(options.size());
		if (choice < 0 && ticks >= phaseLength) choice = random.nextInt(options.size());
		if (choice < 0) return;
		winner = choice;
		round.vote("donor", String.valueOf(round.code(choice)));
		reveal(client, 1);
	}

	private void donorChaos(Minecraft client) {
		if (gap > 0) gap--;
		silence++;
		for (Msg m; gap == 0 && (m = inbox.poll()) != null;) if (fromDonor(m)) unleash(client, Events.find(m.text));
		boolean test = donor.source().equals("Test") && ticks % 160 == 60;
		if (gap == 0 && (silence > CHAOS_SILENCE || test)) { // they went quiet, so the mod picks
			List<ChaosEvent> any = pick(client);
			if (!any.isEmpty()) unleash(client, any.get(0));
		}
		if (ticks >= phaseLength) {
			donor = null;
			say("DONATE CHAOS IS OVER", 100);
			go(Phase.BREAK, 200);
		}
	}

	private void unleash(Minecraft client, ChaosEvent e) {
		if (e == null || !possible(client, e)) return;
		lastPick = e.name;
		gap = CHAOS_GAP;
		silence = 0;
		sound(client, "entity.lightning_bolt.thunder", 1.3f);
		trigger(client, e, 2);
	}

	// ---------- running events ----------

	/** World events need the streamer's own world. In a friend's LAN world only screen events can happen. */
	public boolean possible(Minecraft client, ChaosEvent e) {
		if (config.lessFlashing && e.flashy()) return false;
		if (e.client) return !clientRunning.containsKey(e);
		if (client.getSingleplayerServer() == null || client.level == null) return false;
		if (e.needsMonsters() && client.level.getDifficulty() == Difficulty.PEACEFUL) return false;
		return !e.overworldOnly() || client.level.dimension() == Level.OVERWORLD;
	}

	public void trigger(Minecraft client, ChaosEvent e) { trigger(client, e, 0); }

	public void trigger(Minecraft client, ChaosEvent e, int level) {
		if (client.player == null || !allowed(client)) return;
		if (!e.client) {
			if (client.getSingleplayerServer() != null) ServerSide.start(client.getSingleplayerServer(), client.player.getUUID(), e, level);
			return;
		}
		ClientFx.level = level;
		clientRunning.put(e, new int[] {0, e.length(level)});
		e.begin(null);
	}

	private void tickClientEvents() {
		clientRunning.entrySet().removeIf(en -> {
			en.getKey().run(null, en.getValue()[0]);
			if (++en.getValue()[0] < en.getValue()[1]) return false;
			en.getKey().end(null);
			return true;
		});
		if (clientRunning.isEmpty()) ClientFx.level = 0;
	}

	/** Hands chat's messages to Take Control. With nobody live, pretend viewers play so you can try it. */
	private void takeOrders() {
		for (String order; (order = orders.poll()) != null;) TakeControl.command(order);
		boolean nobodyLive = sources.values().stream().noneMatch(ChatSource::isLive);
		if (TakeControl.inCharge() && (testMode || nobodyLive) && random.nextInt(12) == 0)
			TakeControl.command(FAKE_ORDERS[random.nextInt(FAKE_ORDERS.length)]);
	}

	private void stopClientEvents() {
		clientRunning.keySet().forEach(e -> e.end(null));
		clientRunning.clear();
	}

	/** The panic button: ends every event right now, and super chaos and donate chaos too. */
	public void stopEverything(Minecraft client) {
		stopClientEvents();
		Alerts.clear();
		donors.clear();
		bannerTicks = 0;
		Secrets.cancel();
		calm();
		if (client.getSingleplayerServer() != null) ServerSide.stopAllSoon(client.getSingleplayerServer());
	}

	static void sound(Minecraft client, String id, float pitch) {
		client.getSoundManager().play(Compat.uiSound(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id)), pitch));
	}
}
