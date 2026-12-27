package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.events.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Runs world events inside the streamer's own singleplayer world. Everything here is on the server thread. */
final class ServerSide {
	private static final class Running {
		final ChaosEvent event;
		final Srv srv;
		int t;
		final int length;
		Running(ChaosEvent event, Srv srv) { this.event = event; this.srv = srv; this.length = event.length(srv.level); }
	}

	private static final List<Running> RUNNING = new ArrayList<>();
	private static final Set<UUID> CLEANED = new HashSet<>();
	private static volatile UUID streamer;
	static volatile int failures;
	/** How many events are going on right now. */
	static volatile int running;
	static volatile List<Engine.Timer> timers = List.of();

	static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> { RUNNING.clear(); CLEANED.clear(); InventoryVault.worldOpened(); });
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopAll());
		ServerTickEvents.END_SERVER_TICK.register(ServerSide::tick);
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!Events.slippery || !(player instanceof ServerPlayer p) || !p.getUUID().equals(streamer) || p.isSpectator()) return InteractionResult.PASS;
			ItemStack held = p.getItemInHand(hand);
			if (!(held.getItem() instanceof BlockItem)) return InteractionResult.PASS;
			boolean opensMenu = world.getBlockState(hit.getBlockPos()).getMenuProvider(world, hit.getBlockPos()) != null;
			if (opensMenu && !p.isShiftKeyDown()) return InteractionResult.PASS; // chests and furnaces still open
			Compat.drop(p, held.split(1));
			return InteractionResult.FAIL;
		});
	}

	static void start(MinecraftServer server, UUID player, ChaosEvent event, int level) {
		streamer = player;
		server.execute(() -> {
			Srv srv = new Srv(server, player, level);
			if (srv.player() == null) return;
			// Trying the same event twice restarts it
			RUNNING.removeIf(r -> { if (r.event != event) return false; safely(() -> event.end(r.srv), event); return true; });
			if (safely(() -> event.begin(srv), event) && event.ticks > 0) RUNNING.add(new Running(event, srv));
			running = RUNNING.size();
		});
	}

	static void stopAllSoon(MinecraftServer server) { server.execute(ServerSide::stopAll); }

	private static void stopAll() {
		for (Running r : RUNNING) safely(() -> r.event.end(r.srv), r.event);
		RUNNING.clear();
		timers = List.of();
		running = 0;
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Running> it = RUNNING.iterator(); it.hasNext();) {
			Running r = it.next();
			boolean ok = true;
			if (r.srv.player() != null && r.srv.player().isAlive()) ok = safely(() -> r.event.run(r.srv, r.t), r.event);
			if (!ok || ++r.t >= r.length) {
				it.remove();
				safely(() -> r.event.end(r.srv), r.event);
			}
		}
		running = RUNNING.size();
		timers = RUNNING.stream().map(r -> new Engine.Timer(r.event, r.length - r.t, r.length)).toList();
		if (server.getTickCount() % 20 == 0)
			for (Object o : server.getPlayerList().getPlayers()) {
				ServerPlayer p = (ServerPlayer) o;
				if (CLEANED.add(p.getUUID()) && RUNNING.isEmpty()) Events.cleanUp(new Srv(server, p.getUUID()));
				InventoryVault.check(server, p);
			}
	}

	/** One broken event must never crash a live stream. */
	private static boolean safely(Runnable r, ChaosEvent e) {
		try {
			r.run();
			return true;
		} catch (Exception ex) {
			System.err.println("[Stream Chaos] Event '" + e.name + "' failed: " + ex);
			ex.printStackTrace();
			failures++;
			return false;
		}
	}
}
