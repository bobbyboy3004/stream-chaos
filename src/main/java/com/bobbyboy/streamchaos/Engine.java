package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.chat.Alert;
import com.bobbyboy.streamchaos.chat.ChatSource;
import com.bobbyboy.streamchaos.chat.Platform;
import com.bobbyboy.streamchaos.chat.StreamlabsAlerts;
import com.bobbyboy.streamchaos.events.ChaosEvent;
import com.bobbyboy.streamchaos.events.Events;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;

/** Connects to chat, runs the votes, and starts whatever wins. Everything except onChat is on the client thread. */
public final class Engine implements ChatSource.Listener {
	public enum Phase { OFF, BREAK, VOTING, RESULT }
	private record Msg(Platform platform, String user, String text) {}

	private final ChaosConfig config;
	private final Map<Platform, ChatSource> sources = new EnumMap<>(Platform.class);
	private final Queue<Msg> inbox = new ConcurrentLinkedQueue<>();
	private final Queue<String> orders = new ConcurrentLinkedQueue<>();
	private static final String[] FAKE_ORDERS = {"w", "walk forwards", "w", "a", "d", "s", "jump", "space", "look left", "look right", "look up", "look down", "turn around"};
	private final Deque<String> recent = new ArrayDeque<>();
	private final Map<ChaosEvent, Integer> clientRunning = new LinkedHashMap<>();
	private final Random random = new Random();
	private StreamlabsAlerts streamlabs;
	private boolean connected, toldAboutServers;

	public boolean testMode;
	public Phase phase = Phase.OFF;
	public List<ChaosEvent> options = List.of();
	public VoteRound round = new VoteRound(4);
	public int ticks, phaseLength, winner;

	public Engine(ChaosConfig config) { this.config = config; }

	@Override public void onChat(Platform platform, String user, String message) {
		if (TakeControl.active && orders.size() < 500 && message.length() < 60) orders.add(message);
		if (inbox.size() < 5000 && VoteRound.parse(message) >= 0) inbox.add(new Msg(platform, user, message));
	}

	@Override public void onAlert(Alert alert, String via) { Alerts.report(alert, via); }

	/** Your own world, with or without friends in it, or a friend's LAN world. Never a server. */
	public static boolean allowed(MinecraftClient client) {
		return client.getServer() != null || (client.getCurrentServerEntry() != null && client.getCurrentServerEntry().isLocal());
	}

	/** Call after any platform, username or key change. */
	public void reconnect() {
		disconnect();
		if (!allowed(MinecraftClient.getInstance())) return;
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

	private boolean shouldRun() {
		if (testMode) return true;
		return switch (config.mode) {
			case OFF -> false;
			case ALWAYS -> !sources.isEmpty();
			case AUTO -> sources.values().stream().anyMatch(ChatSource::isLive);
		};
	}

	public void tick(MinecraftClient client) {
		boolean inWorld = client.world != null && client.player != null;
		if (!inWorld) toldAboutServers = false;
		if (!inWorld || !allowed(client)) {
			if (inWorld && !toldAboutServers && !config.platforms.isEmpty()) {
				client.player.sendMessage(Text.literal("[Stream Chaos] This mod is off on servers. It works in singleplayer and in worlds you open to friends."), false);
				toldAboutServers = true;
			}
			Alerts.clear();
			if (connected) disconnect();
			if (phase != Phase.OFF || !clientRunning.isEmpty()) { phase = Phase.OFF; stopClientEvents(); }
			ClientFx.reset();
			testMode = false;
			return;
		}
		if (!connected) reconnect();
		if (client.isPaused()) { inbox.clear(); return; }
		Alerts.tick(client, config);
		tickClientEvents();
		takeOrders();

		if (!shouldRun()) { phase = Phase.OFF; inbox.clear(); return; }
		if (phase == Phase.OFF) go(Phase.BREAK, testMode ? 40 : 200); // a quick first vote when the stream starts
		ticks++;
		switch (phase) {
			case BREAK -> { inbox.clear(); if (ticks >= phaseLength && !TakeControl.active) beginVote(client); }
			case VOTING -> {
				for (Msg m; (m = inbox.poll()) != null;) round.vote(m.platform + ":" + m.user, m.text);
				if (testMode && random.nextInt(8) == 0) round.vote("test" + random.nextInt(400), String.valueOf(1 + (int) Math.min(options.size() - 1, Math.abs(random.nextGaussian()) * 1.6)));
				int left = phaseLength - ticks;
				if (left > 0 && left <= 100 && left % 20 == 0) sound(client, "block.note_block.hat", 1.4f);
				if (left <= 0) finishVote(client);
			}
			case RESULT -> { inbox.clear(); if (ticks >= phaseLength) go(Phase.BREAK, (testMode ? Math.min(10, config.breakSeconds) : config.breakSeconds) * 20); }
			default -> {}
		}
	}

	private void go(Phase next, int length) { phase = next; ticks = 0; phaseLength = length; }

	private void beginVote(MinecraftClient client) {
		List<ChaosEvent> pool = new ArrayList<>();
		for (ChaosEvent e : Events.ALL) if (!config.disabledEvents.contains(e.id) && possible(client, e)) pool.add(e);
		List<ChaosEvent> fresh = new ArrayList<>(pool);
		fresh.removeIf(e -> recent.contains(e.id));
		if (fresh.size() >= 4) pool = fresh;
		if (pool.isEmpty()) { go(Phase.BREAK, 200); return; }
		Collections.shuffle(pool, random);
		options = List.copyOf(pool.subList(0, Math.min(4, pool.size())));
		round = new VoteRound(options.size());
		inbox.clear();
		go(Phase.VOTING, config.voteSeconds * 20);
		sound(client, "block.note_block.pling", 1.2f);
	}

	private void finishVote(MinecraftClient client) {
		winner = round.winner(random);
		for (ChaosEvent e : options) recent.addLast(e.id);
		while (recent.size() > 8) recent.removeFirst();
		go(Phase.RESULT, 90);
		sound(client, "ui.toast.challenge_complete", 1.2f);
		trigger(client, options.get(winner));
	}

	/** World events need the streamer's own world. In a friend's LAN world only screen events can happen. */
	public boolean possible(MinecraftClient client, ChaosEvent e) {
		if (e.client) return !clientRunning.containsKey(e);
		if (client.getServer() == null || client.world == null) return false;
		if (e.needsMonsters() && client.world.getDifficulty() == Difficulty.PEACEFUL) return false;
		return !e.overworldOnly() || client.world.getRegistryKey() == World.OVERWORLD;
	}

	public void trigger(MinecraftClient client, ChaosEvent e) {
		if (client.player == null || !allowed(client)) return;
		if (!e.client) {
			if (client.getServer() != null) ServerSide.start(client.getServer(), client.player.getUuid(), e);
			return;
		}
		clientRunning.put(e, e.ticks);
		e.begin(null);
	}

	private void tickClientEvents() {
		clientRunning.entrySet().removeIf(en -> {
			en.getKey().run(null, en.getKey().ticks - en.getValue());
			en.setValue(en.getValue() - 1);
			if (en.getValue() > 0) return false;
			en.getKey().end(null);
			return true;
		});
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

	/** The panic button: ends every event right now. */
	public void stopEverything(MinecraftClient client) {
		stopClientEvents();
		Alerts.clear();
		if (client.getServer() != null) ServerSide.stopAllSoon(client.getServer());
	}

	static void sound(MinecraftClient client, String id, float pitch) {
		client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(Identifier.ofVanilla(id)), pitch));
	}
}
