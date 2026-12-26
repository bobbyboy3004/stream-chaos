package com.bobbyboy.streamchaos.events;

import com.bobbyboy.streamchaos.ClientFx;
import com.bobbyboy.streamchaos.TakeControl;
import java.util.*;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradedItem;

/** Every event chat can vote for. Add a new one by adding a block to the list. */
public final class Events {
	public static final List<ChaosEvent> ALL = new ArrayList<>();
	/** True while everything you place falls out of your hands. */
	public static volatile boolean slippery;

	private static final String[] TRADER_LINES = {
			"Dirt! Fresh dirt! Only 64 emeralds!", "Where are you going? I have DIRT!", "You look like someone who needs dirt.",
			"Okay, final offer: 64 emeralds.", "I can run too, you know!", "My dirt is hand-picked!"};
	private static final String[] LOOT = {
			"minecraft:diamond 3", "minecraft:golden_apple 2", "minecraft:emerald 64", "minecraft:iron_ingot 32", "minecraft:totem_of_undying 1",
			"minecraft:cooked_beef 32", "minecraft:ender_pearl 8", "minecraft:experience_bottle 32", "minecraft:dirt 1"};

	private static ChaosEvent world(String id, String name, String blurb, int seconds) { return add(new ChaosEvent(id, name, blurb, seconds, false)); }
	private static ChaosEvent screen(String id, String name, String blurb, int seconds) { return add(new ChaosEvent(id, name, blurb, seconds, true)); }
	private static ChaosEvent add(ChaosEvent e) { ALL.add(e); return e; }
	private static String near(double v) { return String.format(Locale.ROOT, "~%.1f", (Srv.RANDOM.nextDouble() * 2 - 1) * v); }

	static {
		// ---------- bobbyboy3004's events ----------
		LetterChunk letters = new LetterChunk();
		world("letter_chunk", "Letter Chunk", "Stand on a block with that letter or fall!", 19)
				.start(letters::start).tick(letters::tick).stop(letters::stop);

		world("zombie_party", "Zombie Party", "You're invited. Sorry.", 0).monsters().start(s -> {
			String[] hats = {"16711680", "65280", "255", "16776960", "16711935"};
			for (int i = 0; i < 14; i++) // the party hats also stop them burning in daylight
				s.summonNear("zombie", "{equipment:{head:{id:\"minecraft:leather_helmet\",count:1,components:{\"minecraft:dyed_color\":" + hats[i % hats.length] + "}}},drop_chances:{head:0.0f}}", 5, 12);
			s.sound("entity.zombie.ambient", 1, 1);
		});

		Tsunami wave = new Tsunami();
		world("water_flow", "Water Flow", "TSUNAMI! Run!", 30).start(wave::start).tick(wave::tick).stop(s -> wave.clear());

		world("where_block", "Where Is My Block?", "Your inventory is gone... for now", 30)
				.start(InventoryVault::hide).stop(s -> InventoryVault.hiding = false);

		world("slippery_hands", "Slippery Hands", "Everything you place gets dropped", 30)
				.start(s -> slippery = true).stop(s -> slippery = false);

		screen("ice_floor", "The Floor Feels Like Ice", "Don't run or you'll slip", 30)
				.start(s -> ClientFx.ice = true).stop(s -> ClientFx.ice = false);

		world("legs", "My Legs Are Killing Me", "Sooo sloooow", 30).start(s -> s.effect("slowness", 30, 3));

		world("night", "What, Is It Night?", "Good night!", 0).overworld().start(s -> s.cmd("time set night"));

		screen("jumping", "I Can't Stop Jumping", "Boing boing boing", 30)
				.start(s -> ClientFx.jumping = true).stop(s -> ClientFx.jumping = false);

		world("fatigue", "Mining Fatigue", "That block looks heavy", 30).start(s -> s.effect("mining_fatigue", 30, 1));

		screen("mouse", "Is My Mouse Dying?", "Your camera is super slow", 30)
				.start(s -> ClientFx.slowMouse = true).stop(s -> ClientFx.slowMouse = false);

		world("low_gravity", "Low Gravity", "One small step...", 30).start(s -> {
			s.modifier("gravity", "gravity", -0.8, "add_multiplied_total");
			s.modifier("fall_damage_multiplier", "fall", -1, "add_multiplied_total");
		}).stop(Events::clearGravity);

		screen("glitch", "Why Is My Screen Glitchy?", "Have you tried turning it off and on?", 30)
				.start(s -> ClientFx.glitch = true).stop(s -> ClientFx.glitch = false);

		WanderingTraderEntity[] trader = new WanderingTraderEntity[1];
		world("leave_me", "Leave Me Alone!", "1 dirt for 64 emeralds. Great deal!", 60).start(s -> {
			WanderingTraderEntity t = (WanderingTraderEntity) EntityType.WANDERING_TRADER.spawn(s.world(), s.spotNear(6, 10), SpawnReason.EVENT);
			if (t == null) return;
			t.setCustomName(Text.literal("Dirt Salesman"));
			t.addCommandTag("streamchaos");
			t.setDespawnDelay(1400);
			t.getOffers().clear();
			t.getOffers().add(new TradeOffer(new TradedItem(Items.EMERALD, 64), new ItemStack(Items.DIRT), 9999, 0, 0f));
			trader[0] = t;
		}).tick((s, t) -> {
			WanderingTraderEntity who = trader[0];
			if (who == null || !who.isAlive()) return;
			ServerPlayerEntity p = s.player();
			if (t % 5 == 0) {
				if (who.squaredDistanceTo(p) > 24 * 24) {
					BlockPos spot = s.spotNear(4, 8);
					who.refreshPositionAndAngles(spot, 0, 0);
				}
				who.getNavigation().startMovingTo(p, 1.15);
			}
			if (t % 120 == 20) p.sendMessage(Text.literal("<Dirt Salesman> " + TRADER_LINES[Srv.RANDOM.nextInt(TRADER_LINES.length)]), false);
		}).stop(s -> { if (trader[0] != null) trader[0].discard(); trader[0] = null; });

		screen("glasses", "I Need Glasses", "Who can even read this?", 30)
				.start(s -> ClientFx.blurry = true).stop(s -> ClientFx.blurry = false);

		screen("take_control", "Take Control", "Chat is playing now. Good luck.", (TakeControl.INTRO + TakeControl.LENGTH) / 20)
				.start(s -> TakeControl.start()).tick((s, t) -> TakeControl.tick()).stop(s -> TakeControl.stop());

		// ---------- extra events ----------
		world("creepers", "Aw Man...", "Three creepers. Good luck.", 0).monsters().start(s -> {
			for (int i = 0; i < 3; i++) s.summonNear("creeper", "", 5, 8);
			s.sound("entity.creeper.primed", 1, 0.8f);
		});
		world("anvils", "Is It Raining?", "Look up. Those are anvils.", 15).tick((s, t) -> {
			if (t % 8 == 0) s.cmd("summon minecraft:falling_block " + near(5) + " ~18 " + near(5)
					+ " {BlockState:{Name:\"minecraft:anvil\"},Time:1,HurtEntities:1b,FallHurtAmount:0.5f,FallHurtMax:8,CancelDrop:1b,DropItem:0b}");
		});
		world("tnt", "A Gift For You!", "It's TNT. The gift is TNT.", 0).start(s -> {
			for (int i = 0; i < 3; i++) s.cmd("summon minecraft:tnt " + near(3) + " ~2 " + near(3) + " {fuse:80s}");
			s.sound("entity.tnt.primed", 1, 1);
		});
		world("chickens", "Chicken Rain", "Bawk bawk bawk", 8).tick((s, t) -> {
			if (t % 5 == 0) s.cmd("summon minecraft:chicken " + near(6) + " ~12 " + near(6));
		});
		world("moon", "To The Moon!", "3... 2... 1... liftoff!", 0).start(s -> {
			s.effect("levitation", 4, 18);
			s.effect("slow_falling", 25, 0);
			s.sound("entity.firework_rocket.launch", 1, 0.8f);
		});
		world("speed", "Gotta Go Fast", "Way too much speed", 30).start(s -> s.effect("speed", 30, 9));
		world("tiny", "I'm So Tiny", "Everything looks huge", 30).start(s -> s.modifier("scale", "tiny", -0.7, "add_multiplied_base"))
				.stop(s -> s.clearModifier("scale", "tiny"));
		world("giant", "I'm So Big", "Watch your head", 30).start(s -> s.modifier("scale", "giant", 1.5, "add_multiplied_base"))
				.stop(s -> s.clearModifier("scale", "giant"));
		world("lights", "Who Turned Off The Lights?", "It's dark in here", 15).start(s -> {
			s.effect("blindness", 15, 0);
			s.effect("darkness", 15, 0);
		});
		world("dizzy", "I Don't Feel So Good", "The world is spinning", 20).start(s -> s.effect("nausea", 20, 0));
		world("butter", "Butterfingers", "You keep dropping your stuff", 30).tick((s, t) -> {
			if (t % 80 == 40 && !s.player().getInventory().getSelectedStack().isEmpty()) {
				s.player().dropSelectedItem(false);
				s.sound("entity.item.pickup", 1, 0.5f);
			}
		});
		world("shuffle", "Who Touched My Stuff?", "Your inventory got shuffled", 0).start(s -> {
			PlayerInventory inv = s.player().getInventory();
			List<ItemStack> items = new ArrayList<>();
			for (int i = 0; i < 36; i++) items.add(inv.getStack(i).copy());
			Collections.shuffle(items, Srv.RANDOM);
			for (int i = 0; i < 36; i++) inv.setStack(i, items.get(i));
			s.sound("entity.enderman.teleport", 1, 1.4f);
		});
		screen("wrong_way", "Wrong Way!", "Your mouse is backwards", 30)
				.start(s -> ClientFx.flipMouse = true).stop(s -> ClientFx.flipMouse = false);
		screen("tunnel", "Tunnel Vision", "You can only see a little circle", 30)
				.start(s -> ClientFx.tunnel = true).stop(s -> ClientFx.tunnel = false);
		screen("noises", "What Was That Noise?", "Probably nothing...", 30)
				.start(s -> ClientFx.noises = true).stop(s -> ClientFx.noises = false);
		screen("disco", "Disco Time", "Party lights!", 20)
				.start(s -> ClientFx.disco = true).stop(s -> ClientFx.disco = false);
		world("lightning", "Zeus Is Mad", "Keep moving!", 12).tick((s, t) -> {
			if (t % 30 == 0) s.cmd("summon minecraft:lightning_bolt " + near(5) + " ~ " + near(5));
		});
		world("cobweb", "Sticky Situation", "You're stuck in cobwebs", 0)
				.start(s -> s.cmd("fill ~-1 ~ ~-1 ~1 ~1 ~1 minecraft:cobweb replace minecraft:air"));
		world("slime", "Big Slime Energy", "He's big and he's bouncy", 0).monsters().start(s -> s.summonNear("slime", "{Size:5}", 6, 9));
		world("lucky", "Lucky Day!", "Chat is being nice for once", 0).start(s -> {
			s.cmd("give @s " + LOOT[Srv.RANDOM.nextInt(LOOT.length)]);
			s.sound("entity.player.levelup", 1, 1);
		});
		world("heal", "Group Hug", "Full health and full food", 0).start(s -> {
			s.effect("instant_health", 1, 5);
			s.effect("saturation", 1, 20);
			s.cmd("particle minecraft:heart ~ ~1 ~ 1 1 1 0 25");
		});
		world("punch", "One Punch", "You're super strong", 20).start(s -> s.effect("strength", 20, 60));
		world("teleport", "Where Am I?", "Teleported somewhere random", 0).overworld().start(s -> {
			BlockPos p = s.player().getBlockPos();
			s.effect("resistance", 5, 4);
			s.cmd("spreadplayers " + p.getX() + " " + p.getZ() + " 0 200 false @s");
			s.sound("entity.enderman.teleport", 1, 1);
		});
		world("golem", "Personal Bodyguard", "An iron golem has your back", 0).start(s -> s.summonNear("iron_golem", "{PlayerCreated:1b}", 2, 4));
		world("cats", "Cat Army", "So many cats", 0).start(s -> { for (int i = 0; i < 10; i++) s.summonNear("cat", "", 2, 6); });
	}

	private static void clearGravity(Srv s) {
		s.clearModifier("gravity", "gravity");
		s.clearModifier("fall_damage_multiplier", "fall");
	}

	/** Undoes anything a crash or a quit in the middle of an event could have left on the player. */
	public static void cleanUp(Srv s) {
		clearGravity(s);
		s.clearModifier("scale", "tiny");
		s.clearModifier("scale", "giant");
		s.cmd("kill @e[tag=streamchaos]");
	}

	public static ChaosEvent byId(String id) {
		for (ChaosEvent e : ALL) if (e.id.equals(id)) return e;
		return null;
	}
}
