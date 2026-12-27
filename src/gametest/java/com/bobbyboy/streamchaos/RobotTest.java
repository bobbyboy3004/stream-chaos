package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.chat.Alert;
import com.bobbyboy.streamchaos.chat.Platform;
import com.bobbyboy.streamchaos.events.ChaosEvent;
import com.bobbyboy.streamchaos.events.Events;
import com.bobbyboy.streamchaos.events.Srv;
import com.bobbyboy.streamchaos.gui.AlertsScreen;
import com.bobbyboy.streamchaos.gui.EventsScreen;
import com.bobbyboy.streamchaos.gui.StreamScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;

/** Opens the real game and tries everything. */
public class RobotTest implements FabricClientGameTest {
	private int bad;

	private void check(boolean ok, String what) {
		System.out.println("[ROBOT] " + (ok ? "ok   " : "FAIL ") + what);
		if (!ok) bad++;
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer s) { return (ServerPlayer) s.getPlayerList().getPlayers().get(0); }
	private static void go(ClientGameTestContext c, String id) { c.runOnClient(m -> StreamChaos.ENGINE.trigger(m, Events.byId(id))); }
	private static void stop(ClientGameTestContext c) { c.runOnClient(m -> StreamChaos.ENGINE.stopEverything(m)); c.waitTicks(3); }
	/** Clears the arena between tests and keeps the robot alive. */
	private static void reset(TestSingleplayerContext w, ClientGameTestContext c) {
		for (String cmd : new String[] {"kill @e[type=!player]", "effect clear @a", "effect give @a resistance infinite 255 true", "effect give @a regeneration infinite 5 true", "effect give @a fire_resistance infinite 0 true", "execute as @a at @s run fill ~-4 ~ ~-4 ~4 ~5 ~4 air replace cobweb"}) w.getServer().runCommand(cmd);
		c.waitTicks(2);
	}
	private static int items(TestSingleplayerContext w) {
		return w.getServer().computeOnServer(s -> { int n = 0; var inv = player(s).getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) n += inv.getItem(i).getCount(); return n; });
	}
	private static int water(TestSingleplayerContext w) {
		return w.getServer().computeOnServer(s -> {
			BlockPos p = player(s).blockPosition();
			int n = 0;
			for (int x = -45; x <= 45; x++) for (int z = -45; z <= 45; z++) for (int y = -5; y <= 10; y++)
				if (player(s).level().getBlockState(p.above(y).offset(x, 0, z)).is(Blocks.WATER)) n++;
			return n;
		});
	}

	private static int count(TestSingleplayerContext w, String type) {
		return w.getServer().computeOnServer(s -> {
			int n = 0;
			for (Entity e : ((ServerLevel) player(s).level()).getAllEntities()) if (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(type)) n++;
			return n;
		});
	}
	/** Checks a command's spelling without running it. The names are looked up while running because Minecraft 26.4 moved them. */
	private static com.mojang.brigadier.ParseResults<?> parse(net.minecraft.server.MinecraftServer s, String command) {
		var source = s.createCommandSourceStack();
		Object commands = s.getCommands();
		try {
			com.mojang.brigadier.CommandDispatcher<Object> old;
			try { old = dispatcher(commands.getClass().getMethod("getDispatcher").invoke(commands)); }
			catch (NoSuchMethodException e) { old = null; }
			if (old != null) return old.parse(command, source);
			Object box = commands.getClass().getMethod("parseBox").invoke(commands);
			Class<?> context = Class.forName("net.minecraft.commands.ParseContext");
			var method = Class.forName("net.minecraft.commands.CommandBox").getDeclaredMethod("parseWithContext", String.class, context);
			method.setAccessible(true);
			return (com.mojang.brigadier.ParseResults<?>) method.invoke(box, command, context.getMethod("of", source.getClass()).invoke(null, source));
		} catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
	}
	@SuppressWarnings("unchecked") private static com.mojang.brigadier.CommandDispatcher<Object> dispatcher(Object o) { return (com.mojang.brigadier.CommandDispatcher<Object>) o; }

	private static int ground(TestSingleplayerContext w) {
		return w.getServer().computeOnServer(s -> {
			var world = player(s).level();
			int n = 0, cx = player(s).blockPosition().getX() & ~15, cz = player(s).blockPosition().getZ() & ~15;
			for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = world.getMinY(); y < world.getMinY() + 30; y++)
				if (!world.getBlockState(new BlockPos(cx + x, y, cz + z)).isAir()) n++;
			return n;
		});
	}

	@Override public void runTest(ClientGameTestContext c) {
		Srv.loud = true;
		// The flashing lights warning comes first, and the mod stays off until you agree
		c.runOnClient(m -> { StreamChaos.CONFIG.superChance = 0; StreamChaos.CONFIG.agreed = false; StreamChaos.CONFIG.lessFlashing = true; });
		c.waitForScreen(com.bobbyboy.streamchaos.gui.WarningScreen.class);
		check(!c.computeOnClient(Engine::allowed), "the mod is off before agreeing");
		c.waitTicks(70);
		c.takeScreenshot("warning");
		c.clickScreenButton("No, keep the mod off");
		check(!c.computeOnClient(m -> StreamChaos.CONFIG.agreed), "saying no keeps it off");
		c.clickScreenButton("menu.options");
		c.clickScreenButton("Stream...");
		c.waitForScreen(com.bobbyboy.streamchaos.gui.WarningScreen.class);
		c.waitTicks(70);
		c.clickScreenButton("I agree: less flashing (safer)");
		c.waitForScreen(StreamScreen.class);
		check(c.computeOnClient(m -> StreamChaos.CONFIG.agreed && StreamChaos.CONFIG.lessFlashing), "agreeing turns it on, with less flashing");
		c.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen());
		c.clickScreenButton("menu.options");
		c.takeScreenshot("options");
		c.clickScreenButton("Stream...");
		c.waitForScreen(StreamScreen.class);
		c.runOnClient(m -> { StreamChaos.CONFIG.setMulti(true); StreamChaos.CONFIG.toggle(Platform.TWITCH); StreamChaos.CONFIG.toggle(Platform.TIKTOK); });
		c.setScreen(() -> new StreamScreen(null));
		c.waitTicks(2);
		c.takeScreenshot("stream-menu");
		c.setScreen(() -> new EventsScreen(null));
		c.waitTicks(2);
		c.takeScreenshot("events-menu");
		c.setScreen(() -> new AlertsScreen(null));
		c.waitTicks(2);
		c.takeScreenshot("alerts-menu");
		c.runOnClient(m -> StreamChaos.CONFIG.platforms.clear());
		c.setScreen(() -> new net.minecraft.client.gui.screens.TitleScreen());

		try (TestSingleplayerContext w = c.worldBuilder().create()) {
			c.waitTicks(100); // let the world draw
			for (String cmd : new String[] {"gamemode survival @a", "difficulty normal", "effect give @a resistance infinite 255 true", "effect give @a regeneration infinite 5 true", "give @a dirt 64", "give @a diamond 5"}) w.getServer().runCommand(cmd);
			c.waitTicks(10);

			check(c.computeOnClient(m -> Events.ALL.stream().filter(ChaosEvent::flashy).noneMatch(e -> StreamChaos.ENGINE.possible(m, e))), "less flashing blocks every flashy event");
			check(c.computeOnClient(m -> Events.ALL.stream().filter(ChaosEvent::flashy).count()) == 13, "13 flashy events");
			c.runOnClient(m -> StreamChaos.CONFIG.lessFlashing = false);

			// Voting panel and cards
			c.runOnClient(m -> StreamChaos.ENGINE.testMode = true);
			c.waitTicks(260);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.phase) == Engine.Phase.VOTING, "a vote starts");
			c.runOnClient(m -> {
				Alerts.add(new Alert(Alert.Kind.DONATION, "Test", 0, "Big Fan", "donated $3.00", 3, "Keep going! Please vote for the tsunami again chat"));
				Alerts.add(new Alert(Alert.Kind.DONATION, "Test", 0, "Chris", "donated $5.00", 5, "Can you say hi to my dog?"));
				Alerts.add(Alert.follow(Platform.TWITCH, "NewFan"));
			});
			c.waitTicks(40);
			c.takeScreenshot("vote-and-cards");
			check(c.computeOnClient(m -> Alerts.SHOWN.size()) == 3, "donation and follow cards show");
			c.runOnClient(m -> StreamChaos.ENGINE.testMode = false);
			stop(c);

			// Super chaos: black screen, then five hard rounds, then it's over
			c.runOnClient(m -> { StreamChaos.CONFIG.voteSeconds = 10; StreamChaos.CONFIG.breakSeconds = 5; StreamChaos.ENGINE.testMode = true; StreamChaos.ENGINE.startSuper(); });
			c.waitTicks(100);
			c.takeScreenshot("super-chaos-intro");
			c.waitTicks(100);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.superChaos() && StreamChaos.ENGINE.phase == Engine.Phase.VOTING), "super chaos starts");
			c.takeScreenshot("super-chaos-board");
			c.runOnClient(m -> StreamChaos.ENGINE.superLeft = 1); // skip to the last round
			for (int i = 0; i < 60 && c.computeOnClient(m -> StreamChaos.ENGINE.superChaos()); i++) c.waitTicks(10);
			check(!c.computeOnClient(m -> StreamChaos.ENGINE.superChaos()), "super chaos ends");
			c.runOnClient(m -> StreamChaos.ENGINE.testMode = false);
			stop(c);
			reset(w, c);

			// Random: the light runs, stops on the right event, and that event happens with a timer
			c.runOnClient(m -> { StreamChaos.CONFIG.voteSeconds = 90; StreamChaos.ENGINE.testMode = true; });
			for (int i = 0; i < 40 && c.computeOnClient(m -> StreamChaos.ENGINE.phase) != Engine.Phase.VOTING; i++) c.waitTicks(10);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.randomRow && StreamChaos.ENGINE.options.size() == 4), "the board has 4 events and Random");
			c.runOnClient(m -> {
				StreamChaos.ENGINE.options = java.util.List.of(Events.byId("speed"), Events.byId("tunnel"), Events.byId("giant"), Events.byId("legs"));
				StreamChaos.ENGINE.startRoulette(2);
			});
			c.waitTicks(20);
			c.takeScreenshot("roulette");
			for (int i = 0; i < 40 && c.computeOnClient(m -> StreamChaos.ENGINE.phase) != Engine.Phase.RESULT; i++) c.waitTicks(5);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.phase == Engine.Phase.RESULT && StreamChaos.ENGINE.winner == 2), "roulette stops where it should");
			c.waitTicks(22);
			c.takeScreenshot("winner-flying");
			c.waitTicks(25);
			c.takeScreenshot("winner-in-corner");
			check(c.computeOnClient(m -> StreamChaos.ENGINE.timers().stream().anyMatch(t -> t.event().id.equals("giant") && t.left() > 400)), "the timer shows");
			c.runOnClient(m -> { StreamChaos.CONFIG.clearBoard = true; StreamChaos.CONFIG.voteSeconds = 10; StreamChaos.ENGINE.testMode = false; });
			stop(c);
			c.waitTicks(3);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.timers().isEmpty()), "timers go away");
			reset(w, c);

			// Secret events: obeying is safe, disobeying turns everything red until 100 blocks are mined
			c.runOnClient(m -> { StreamChaos.CONFIG.secretChance = 0; Secrets.begin(m, Secrets.Secret.STOP); });
			c.waitTicks(60);
			c.takeScreenshot("secret-stop");
			c.waitTicks(90);
			check(c.computeOnClient(m -> Secrets.now == null && !Secrets.red()), "standing still survives STOP");
			c.runOnClient(m -> Secrets.begin(m, Secrets.Secret.STOP));
			c.waitTicks(40);
			c.getInput().holdKeyFor(o -> o.keyUp, 5);
			c.waitTicks(5);
			check(c.computeOnClient(m -> Secrets.red()), "moving during STOP turns everything red");
			c.waitTicks(150);
			c.takeScreenshot("red-takeover");
			c.runOnClient(m -> m.gameMode.destroyBlock(m.player.blockPosition().offset(1, -1, 0)));
			c.waitTicks(3);
			check(c.computeOnClient(m -> Secrets.redLeft) == 99, "mining a block counts: " + c.computeOnClient(m -> Secrets.redLeft) + " left");
			c.runOnClient(m -> { for (int i = 0; i < 99; i++) Secrets.mined(m); });
			check(c.computeOnClient(m -> !Secrets.red()), "100 blocks end it");
			c.waitTicks(20);
			c.runOnClient(m -> Secrets.begin(m, Secrets.Secret.JUMP));
			c.getInput().holdKeyFor(o -> o.keyJump, 160);
			check(c.computeOnClient(m -> Secrets.now == null && !Secrets.red()), "10 jumps survive JUMP");
			w.getServer().runCommand("execute as @p at @s run fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 dirt"); // the mined hole would trap the robot
			c.runOnClient(m -> Secrets.begin(m, Secrets.Secret.KEEP_MOVING));
			c.getInput().holdKeyFor(o -> o.keyLeft, 210);
			check(c.computeOnClient(m -> Secrets.now == null && !Secrets.red()), "walking survives KEEP MOVING");
			c.runOnClient(m -> Secrets.begin(m, Secrets.Secret.HIDE));
			c.getInput().holdKeyFor(o -> o.keyShift, 160);
			check(c.computeOnClient(m -> Secrets.now == null && !Secrets.red()), "sneaking survives HIDE");
			c.runOnClient(m -> { Secrets.begin(m, Secrets.Secret.SPIN); });
			for (int i = 0; i < 40; i++) { c.runOnClient(m -> m.player.turn(300, 0)); c.waitTicks(1); }
			check(c.computeOnClient(m -> Secrets.now == null && !Secrets.red()), "spinning survives SPIN");
			c.runOnClient(m -> { Secrets.begin(m, Secrets.Secret.LOOK_UP); m.player.turn(0, -900); });
			c.waitTicks(25);
			check(c.computeOnClient(m -> Secrets.now == null && !Secrets.red()), "looking up survives LOOK UP");
			c.runOnClient(m -> m.player.turn(0, 500));
			for (Secrets.Secret secret : new Secrets.Secret[] {Secrets.Secret.LOOK_UP, Secrets.Secret.JUMP, Secrets.Secret.RUN, Secrets.Secret.HIDE, Secrets.Secret.SPIN, Secrets.Secret.DIG, Secrets.Secret.KEEP_MOVING}) {
				c.runOnClient(m -> Secrets.begin(m, secret));
				c.waitTicks(secret.grace + secret.length + 5);
				check(c.computeOnClient(m -> Secrets.red()), "ignoring " + secret.title + " turns everything red");
				c.runOnClient(m -> Secrets.cancel());
			}
			reset(w, c);

			// Donors
			c.runOnClient(m -> StreamChaos.ENGINE.onAlert(new Alert(Alert.Kind.DONATION, "Kick", 0, "Jimmy Bob", "donated $100", 100, ""), "robot"));
			c.waitTicks(20);
			c.takeScreenshot("donation-middle");
			check(c.computeOnClient(m -> StreamChaos.ENGINE.phase) == Engine.Phase.DONOR_PICK, "$100 lets them pick");
			int code = c.computeOnClient(m -> StreamChaos.ENGINE.round.code(2));
			c.runOnClient(m -> StreamChaos.ENGINE.onChat(Platform.KICK, "someone_else", "someone_else", "" + code));
			c.waitTicks(5);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.phase) == Engine.Phase.DONOR_PICK, "nobody else can pick for them");
			c.runOnClient(m -> StreamChaos.ENGINE.onChat(Platform.KICK, "jimmybob", "JimmyBob", "" + code));
			c.waitTicks(5);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.phase == Engine.Phase.RESULT && StreamChaos.ENGINE.winner == 2), "their number is chosen");
			stop(c);
			reset(w, c);
			c.runOnClient(m -> StreamChaos.ENGINE.onAlert(new Alert(Alert.Kind.DONATION, "Kick", 0, "Jimmy Bob", "donated $500", 500, ""), "robot"));
			c.waitTicks(20);
			check(c.computeOnClient(m -> StreamChaos.ENGINE.phase) == Engine.Phase.DONOR_CHAOS, "$500 starts donate chaos");
			c.runOnClient(m -> StreamChaos.ENGINE.onChat(Platform.KICK, "jimmybob", "JimmyBob", "zombie party!!"));
			c.waitTicks(40);
			c.takeScreenshot("donate-chaos");
			check(count(w, "zombie") >= 60, "donate chaos zombies: " + count(w, "zombie"));
			stop(c);
			reset(w, c);

			// Chat takes over
			go(c, "take_control");
			c.waitTicks(TakeControl.INTRO + 5);
			c.runOnClient(m -> { TakeControl.stop(); TakeControl.start(); TakeControl.ticks = TakeControl.INTRO; });
			double[] before = c.computeOnClient(m -> new double[] {m.player.getX(), m.player.getZ(), m.player.getYRot()});
			for (int i = 0; i < 3; i++) { c.runOnClient(m -> { TakeControl.command("walk forwards"); TakeControl.command("look right"); }); c.waitTicks(10); }
			c.takeScreenshot("take-control");
			double[] after = c.computeOnClient(m -> new double[] {m.player.getX(), m.player.getZ(), m.player.getYRot()});
			check(Math.hypot(after[0] - before[0], after[1] - before[1]) > 1, "chat can walk: moved " + Math.hypot(after[0] - before[0], after[1] - before[1]));
			check(Math.abs(after[2] - before[2]) > 10, "chat can look: turned " + (after[2] - before[2]));
			stop(c);
			check(c.computeOnClient(m -> !TakeControl.active), "you get control back");

			// Inventory goes away and comes back
			c.waitTicks(30); // dead zombies drop things a moment later
			w.getServer().runCommand("kill @e[type=item]");
			c.waitTicks(2);
			int had = items(w);
			go(c, "where_block");
			c.waitTicks(10);
			int hidden = items(w);
			check(had >= 69 && hidden == 0, "inventory hides (" + had + " items, then " + hidden + ")");
			// Something picked up in the middle must not push anything out
			w.getServer().runCommand("give @a stick 3");
			stop(c);
			c.waitTicks(30);
			check(items(w) == had + 3, "inventory comes back (" + had + " and 3 new ones, now " + items(w) + ")");

			// Tsunami arrives and cleans up after itself
			w.getServer().runCommand("execute at @a run setblock ~8 ~-1 ~8 water"); // a natural pond that has to survive
			c.waitTicks(5);
			BlockPos pond = w.getServer().computeOnServer(s -> player(s).blockPosition().offset(8, -1, 8));
			for (int time : new int[] {70, 200, 420, 420, 590}) {
				go(c, "water_flow");
				c.waitTicks(time);
				int wet = water(w);
				if (time == 70) c.takeScreenshot("tsunami");
				stop(c);
				c.waitTicks(40);
				int near = water(w);
				check(near <= 1, "no tsunami water left around the player: " + near);
								check(wet > 100, "tsunami has water after " + time + " ticks: " + wet);
				boolean kept = w.getServer().computeOnServer(s -> player(s).level().getBlockState(pond).is(Blocks.WATER));
				double pushed = w.getServer().computeOnServer(s -> Math.sqrt(player(s).distanceToSqr(pond.getX(), pond.getY(), pond.getZ())));
				check(kept, "the pond is still there (player is " + Math.round(pushed) + " blocks away)");
				w.getServer().runCommand("execute at @a run tp @a " + (pond.getX() - 8) + " " + (pond.getY() + 1) + " " + (pond.getZ() - 8));
				c.waitTicks(20);
				check(water(w) == 1, "no tsunami water left around the start: " + (water(w) - 1));
			}

			// The rest
			for (ChaosEvent e : Events.ALL) {
				if (e.id.equals("take_control") || e.id.equals("where_block") || e.id.equals("water_flow") || e.id.equals("letter_chunk") || e.id.equals("teleport")) continue;
				System.out.println("[ROBOT] trying " + e.id);
				int failures = ServerSide.failures;
				go(c, e.id);
				c.waitTicks(e.id.equals("leave_me") || e.id.equals("anvils") ? 60 : 25);
				if ((e.client && e.ticks > 0) || e.id.equals("leave_me") || e.id.equals("zombie_party") || e.id.equals("giant") || e.id.equals("tiny")) c.takeScreenshot("event-" + e.id);
				check(ServerSide.failures == failures, e.id);
				if (e.id.equals("zombie_party")) check(count(w, "zombie") >= 10, "zombies came: " + count(w, "zombie"));
				if (e.id.equals("leave_me")) check(count(w, "wandering_trader") == 1, "dirt salesman came");
				if (e.id.equals("golem")) check(count(w, "iron_golem") == 1, "golem came");
				if (e.id.equals("cats")) check(count(w, "cat") >= 8, "cats came");
				if (e.id.equals("low_gravity")) check(w.getServer().computeOnServer(s -> player(s).getAttributeValue(Attributes.GRAVITY)) < 0.03, "gravity is low");
				if (e.id.equals("legs")) check(w.getServer().computeOnServer(s -> player(s).getAttributeValue(Attributes.MOVEMENT_SPEED)) < 0.05, "legs are slow");
				if (e.id.equals("tiny")) check(w.getServer().computeOnServer(s -> player(s).getBbHeight()) < 1, "you are tiny");
				stop(c);
				if (e.id.equals("leave_me")) check(count(w, "wandering_trader") == 0, "dirt salesman leaves");
				if (e.id.equals("low_gravity")) check(w.getServer().computeOnServer(s -> player(s).getAttributeValue(Attributes.GRAVITY)) > 0.07, "gravity comes back");
				reset(w, c);
			}
			// Everything again on the hardest level
			for (ChaosEvent e : Events.ALL) {
				if (e.id.equals("take_control") || e.id.equals("letter_chunk") || e.id.equals("teleport")) continue;
				System.out.println("[ROBOT] trying " + e.id + " on the hardest level");
				int failures = ServerSide.failures;
				c.runOnClient(m -> StreamChaos.ENGINE.trigger(m, e, 2));
				c.waitTicks(12);
				check(ServerSide.failures == failures, "hardest " + e.id);
				stop(c);
				reset(w, c);
			}
			check(w.getServer().computeOnServer(s -> player(s).getMaxHealth()) == 20, "hearts are back to normal");
			check(w.getServer().computeOnServer(s -> s.tickRateManager().tickrate()) == 20, "time is back to normal");
			for (String command : Srv.USED) {
				String wrong = w.getServer().computeOnServer(s -> {
					var parsed = parse(s, "execute as @p at @s run " + command);
					return parsed.getReader().canRead() ? parsed.getExceptions().values().toString() : "";
				});
				if (!wrong.isEmpty()) check(false, "typo in " + command + " " + wrong);
			}
			check(Srv.USED.size() > 200, "commands without typos: " + Srv.USED.size());
			go(c, "teleport");
			c.waitTicks(40);

			// Last, because it eats the ground
			reset(w, c);
			w.getServer().runCommand("execute as @p at @s align xz run tp @s 1000.5 ~3 1000.5"); // the middle of a chunk
			c.waitTicks(60);
			go(c, "letter_chunk");
			c.waitTicks(20);
			c.takeScreenshot("letter-chunk");
			check(!c.computeOnClient(m -> ClientFx.letter).isEmpty(), "letter shows");
			int ground = ground(w);
			c.waitTicks(350);
			check(ground > 256 && ground(w) < ground, "chunk vanishes: " + ground + " blocks, then " + ground(w));
			check(ServerSide.failures == 0, "no event crashed");
			c.takeScreenshot("letter-chunk-after");
		}
		System.out.println("[ROBOT] finished, " + bad + " problems");
		if (bad > 0) throw new AssertionError(bad + " checks failed, look for [ROBOT] FAIL");
	}
}
