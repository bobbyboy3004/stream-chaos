package com.bobbyboy.streamchaos.events;

import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.ClientFx;
import com.bobbyboy.streamchaos.TakeControl;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Every event chat can vote for. Add a new one by adding a block to the list. */
public final class Events {
	public static final List<ChaosEvent> ALL = new ArrayList<>();
	/** True while everything you place falls out of your hands. */
	public static volatile boolean slippery;

	private static final Map<String, String> BODY = new LinkedHashMap<>();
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
		world("letter_chunk", "Letter Chunk", "Stand on a block with that letter or fall!", 23).sameLength()
				.start(letters::start).tick(letters::tick).stop(letters::stop);

		world("zombie_party", "Zombie Party", "You're invited. Sorry.", 0).monsters().start(s -> {
			String[] hats = {"16711680", "65280", "255", "16776960", "16711935"};
			for (int i = 0; i < s.n(14); i++) // the party hats also stop them burning in daylight
				s.monster("zombie", "{equipment:{head:{id:\"minecraft:leather_helmet\",count:1,components:{\"minecraft:dyed_color\":" + hats[i % hats.length] + "}}},drop_chances:{head:0.0f}}", 5, 12);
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

		world("legs", "My Legs Are Killing Me", "Sooo sloooow", 30).start(s -> s.effect("slowness", s.secs(30), s.amp(3)));

		world("night", "What, Is It Night?", "Good night!", 0).overworld().guests().start(s -> s.cmd("time set night"));

		screen("jumping", "I Can't Stop Jumping", "Boing boing boing", 30)
				.start(s -> ClientFx.jumping = true).stop(s -> ClientFx.jumping = false);

		world("fatigue", "Mining Fatigue", "That block looks heavy", 30).guests().start(s -> s.effect("mining_fatigue", s.secs(30), s.amp(1)));

		screen("mouse", "Is My Mouse Dying?", "Your camera is super slow", 30)
				.start(s -> ClientFx.slowMouse = true).stop(s -> ClientFx.slowMouse = false);

		world("low_gravity", "Low Gravity", "One small step...", 30).start(s -> {
			s.modifier("gravity", "gravity", -0.8, "add_multiplied_total");
			s.modifier("fall_damage_multiplier", "fall", -1, "add_multiplied_total");
		}).stop(Events::clearGravity);

		screen("glitch", "Why Is My Screen Glitchy?", "Have you tried turning it off and on?", 30)
				.start(s -> ClientFx.glitch = true).stop(s -> ClientFx.glitch = false);

		WanderingTrader[] trader = new WanderingTrader[1];
		world("leave_me", "Leave Me Alone!", "1 dirt for 64 emeralds. Great deal!", 60).start(s -> {
			WanderingTrader t = (WanderingTrader) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("wandering_trader")).spawn(s.world(), s.spotNear(6, 10), EntitySpawnReason.EVENT);
			if (t == null) return;
			t.setCustomName(Component.literal("Dirt Salesman"));
			t.addTag("streamchaos");
			t.setDespawnDelay(1400);
			t.getOffers().clear();
			t.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, 64), new ItemStack(Items.DIRT), 9999, 0, 0f));
			trader[0] = t;
		}).tick((s, t) -> {
			WanderingTrader who = trader[0];
			if (who == null || !who.isAlive()) return;
			ServerPlayer p = s.player();
			if (t % 5 == 0) {
				if (who.distanceToSqr(p) > 24 * 24) {
					BlockPos spot = s.spotNear(4, 8);
					who.snapTo(spot, 0, 0);
				}
				who.getNavigation().moveTo(p, 1.15);
			}
			if (t % 120 == 20) Compat.tell(p, Component.literal("<Dirt Salesman> " + TRADER_LINES[Srv.RANDOM.nextInt(TRADER_LINES.length)]));
		}).stop(s -> { if (trader[0] != null) trader[0].discard(); trader[0] = null; });

		screen("glasses", "I Need Glasses", "Who can even read this?", 30)
				.start(s -> ClientFx.blurry = true).stop(s -> ClientFx.blurry = false);

		screen("take_control", "Take Control", "Chat is playing now. Good luck.", (TakeControl.INTRO + TakeControl.LENGTH) / 20).sameLength()
				.start(s -> TakeControl.start()).tick((s, t) -> TakeControl.tick()).stop(s -> TakeControl.stop());

		// ---------- extra events ----------
		world("creepers", "Aw Man...", "Three creepers. Good luck.", 0).monsters().start(s -> {
			for (int i = 0; i < s.n(3); i++) s.monster("creeper", "", 5, 9);
			s.sound("entity.creeper.primed", 1, 0.8f);
		});
		world("anvils", "Is It Raining?", "Look up. Those are anvils.", 15).tick((s, t) -> {
			if (t % (s.level == 0 ? 8 : 2) == 0) s.cmd("summon minecraft:falling_block " + near(5) + " ~18 " + near(5)
					+ " {BlockState:{Name:\"minecraft:anvil\"},Time:1,HurtEntities:1b,FallHurtAmount:0.5f,FallHurtMax:8,CancelDrop:1b,DropItem:0b}");
		});
		world("tnt", "A Gift For You!", "It's TNT. The gift is TNT.", 0).start(s -> {
			for (int i = 0; i < Math.min(30, s.n(3)); i++) s.cmd("summon minecraft:tnt " + near(3) + " ~2 " + near(3) + " {fuse:80s}");
			s.sound("entity.tnt.primed", 1, 1);
		});
		world("chickens", "Chicken Rain", "Bawk bawk bawk", 8).tick((s, t) -> {
			if (t % (5 - s.level * 2) == 0) s.rain("chicken", "", 6, 12);
		});
		world("moon", "To The Moon!", "3... 2... 1... liftoff!", 0).start(s -> {
			s.effect("levitation", 4, 18 + s.level * 15);
			if (s.level < 2) s.effect("slow_falling", 25, 0); else s.effect("resistance", 25, 3);
			s.sound("entity.firework_rocket.launch", 1, 0.8f);
		});
		world("speed", "Gotta Go Fast", "Way too much speed", 30).start(s -> s.effect("speed", s.secs(30), 9 + s.level * 15));
		world("tiny", "I'm So Tiny", "Everything looks huge", 30).guests().start(s -> s.modifier("scale", "tiny", -0.7 - s.level * 0.1, "add_multiplied_base"))
				.stop(s -> s.clearModifier("scale", "tiny"));
		world("giant", "I'm So Big", "Watch your head", 30).guests().start(s -> s.modifier("scale", "giant", 1.5 + s.level * 2, "add_multiplied_base"))
				.stop(s -> s.clearModifier("scale", "giant"));
		world("lights", "Who Turned Off The Lights?", "It's dark in here", 15).guests().start(s -> {
			s.effect("blindness", s.secs(15), 0);
			s.effect("darkness", s.secs(15), 0);
		});
		world("dizzy", "I Don't Feel So Good", "The world is spinning", 20).guests().start(s -> s.effect("nausea", s.secs(20), 0));
		world("butter", "Butterfingers", "You keep dropping your stuff", 30).tick((s, t) -> {
			if (t % (80 / (1 + s.level * 2)) == 10 && !s.player().getInventory().getSelectedItem().isEmpty()) {
				s.player().drop(false);
				s.sound("entity.item.pickup", 1, 0.5f);
			}
		});
		world("shuffle", "Who Touched My Stuff?", "Your inventory got shuffled", 0).guests().start(s -> {
			Inventory inv = s.player().getInventory();
			List<ItemStack> items = new ArrayList<>();
			for (int i = 0; i < 36; i++) items.add(inv.getItem(i).copy());
			Collections.shuffle(items, Srv.RANDOM);
			for (int i = 0; i < 36; i++) inv.setItem(i, items.get(i));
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
			if (t % (30 - s.level * 5) == 0) s.cmd("summon minecraft:lightning_bolt " + near(5) + " ~ " + near(5));
		});
		world("cobweb", "Sticky Situation", "You're stuck in cobwebs", 0).guests()
				.start(s -> s.cmd("fill ~-" + (1 + s.level) + " ~ ~-" + (1 + s.level) + " ~" + (1 + s.level) + " ~" + (1 + s.level) + " ~" + (1 + s.level) + " minecraft:cobweb replace minecraft:air"));
		world("slime", "Big Slime Energy", "He's big and he's bouncy", 0).monsters().start(s -> { for (int i = 0; i < 1 + s.level * 2; i++) s.monster("slime", "{Size:" + (5 + s.level * 2) + "}", 6, 11); });
		world("lucky", "Lucky Day!", "Chat is being nice for once", 0).guests().start(s -> {
			s.cmd("give @s " + LOOT[Srv.RANDOM.nextInt(LOOT.length)]);
			s.sound("entity.player.levelup", 1, 1);
		});
		world("heal", "Group Hug", "Full health and full food", 0).guests().start(s -> {
			s.effect("instant_health", 1, 5);
			s.effect("saturation", 1, 20);
			s.cmd("particle minecraft:heart ~ ~1 ~ 1 1 1 0 25");
		});
		world("punch", "One Punch", "You're super strong", 20).guests().start(s -> s.effect("strength", s.secs(20), 60));
		world("teleport", "Where Am I?", "Teleported somewhere random", 0).guests().overworld().start(s -> {
			BlockPos p = s.player().blockPosition();
			s.effect("resistance", 5, 4);
			s.cmd("spreadplayers " + p.getX() + " " + p.getZ() + " 0 " + (200 + s.level * 800) + " false @s");
			s.sound("entity.enderman.teleport", 1, 1);
		});
		world("golem", "Personal Bodyguard", "An iron golem has your back", 0).guests().start(s -> s.summonNear("iron_golem", "{PlayerCreated:1b}", 2, 4));
		world("cats", "Cat Army", "So many cats", 0).guests().start(s -> { for (int i = 0; i < s.n(10); i++) s.summonNear("cat", "", 2, 6); });

		// ---------- monsters ----------
		mobs("skeletons", "Bad To The Bone", "Skeletons with hats", 6, "skeleton", "{equipment:{head:{id:\"minecraft:iron_helmet\",count:1},mainhand:{id:\"minecraft:bow\",count:1}},drop_chances:{head:0.0f}}", "entity.skeleton.ambient");
		mobs("spiders", "Itsy Bitsy Spiders", "They are not itsy or bitsy", 6, "spider", "", "entity.spider.ambient");
		mobs("cave_spiders", "Tiny And Toxic", "Small spiders, big problem", 5, "cave_spider", "", "entity.spider.ambient");
		mobs("babies", "Baby Stampede", "So small. So fast.", 7, "zombie", "{IsBaby:1b,equipment:{head:{id:\"minecraft:golden_helmet\",count:1}},drop_chances:{head:0.0f}}", "entity.zombie.ambient");
		mobs("phantoms", "Look Up!", "Phantoms are circling", 4, "phantom", "", "entity.phantom.ambient");
		mobs("vexes", "Tiny Angry Ghosts", "They fly through walls", 5, "vex", "{life_ticks:600}", "entity.vex.ambient");
		mobs("silverfish", "Infestation", "Something is crawling", 12, "silverfish", "", "entity.silverfish.ambient");
		mobs("endermites", "Purple Bugs", "Ew ew ew ew", 10, "endermite", "", "entity.endermite.ambient");
		mobs("blazes", "Too Hot", "Bring a snowball", 3, "blaze", "", "entity.blaze.ambient");
		mobs("witches", "Witch Meeting", "They brought potions", 3, "witch", "", "entity.witch.ambient");
		mobs("pillagers", "Crossbow Club", "They don't miss much", 5, "pillager", "{equipment:{mainhand:{id:\"minecraft:crossbow\",count:1}}}", "entity.pillager.ambient");
		mobs("vindicators", "Axe Day", "HERE'S JOHNNY!", 3, "vindicator", "{equipment:{mainhand:{id:\"minecraft:iron_axe\",count:1}}}", "entity.vindicator.ambient");
		mobs("ravager", "Angry Cow", "That is not a cow", 1, "ravager", "", "entity.ravager.roar");
		mobs("evoker", "Magic Show", "Watch the floor", 1, "evoker", "", "entity.evoker.prepare_summon");
		mobs("magma", "Hot Jelly", "Bouncy and burning", 3, "magma_cube", "{Size:3}", "entity.magma_cube.squish");
		mobs("breeze", "Windy Day", "Hold on to something", 2, "breeze", "", "entity.breeze.idle_ground");
		mobs("ghast", "Big Cry Baby", "It's crying fire at you", 1, "ghast", "", "entity.ghast.scream");
		mobs("charged", "Supercharged", "One creeper. Very blue.", 1, "creeper", "{powered:1b}", "entity.creeper.primed");
		mobs("bunny", "Killer Bunny", "Look at its red eyes", 2, "rabbit", "{RabbitType:99}", "entity.rabbit.attack");
		mobs("wither_skeletons", "Tall Dark And Bony", "Don't let them touch you", 3, "wither_skeleton", "{equipment:{mainhand:{id:\"minecraft:stone_sword\",count:1}}}", "entity.wither_skeleton.ambient");
		world("warden", "Don't Make A Sound", "The Warden is here for 30 seconds", 30).monsters().start(s -> {
			for (int i = 0; i < 1 + s.level; i++) s.monster("warden", "{Tags:[\"sc_warden\"]}", 10, 14);
			s.sound("entity.warden.emerge", 1, 1);
		}).stop(s -> s.cmd("kill @e[type=minecraft:warden,tag=sc_warden]"));

		// ---------- animals and friends ----------
		animals("pigs", "Pig Parade", "Oink oink oink", 10, "pig", "");
		animals("sheep", "Rainbow Sheep", "They change color!", 8, "sheep", "{CustomName:\"jeb_\"}");
		animals("wolves", "Puppy Party", "Good boys, all of them", 7, "wolf", "");
		animals("parrots", "Parrot Party", "Pretty birds", 8, "parrot", "");
		animals("frogs", "Ribbit", "Frogs! Frogs everywhere!", 10, "frog", "");
		animals("bees", "Bee Careful", "Please don't hit one", 10, "bee", "");
		animals("goats", "Goat Gang", "They like to push people", 7, "goat", "");
		animals("snowmen", "Do You Wanna Build?", "Snow golems for everyone", 5, "snow_golem", "");
		animals("villagers", "Family Reunion", "Hrmmm. Hrmmm. Hrmmm.", 8, "villager", "");
		world("horse", "A Free Horse!", "It even has a saddle", 0).guests().start(s -> s.summonNear("horse", "{Tame:1b,equipment:{saddle:{id:\"minecraft:saddle\",count:1}}}", 2, 4));

		// ---------- things falling from the sky ----------
		rain("cows", "It's Raining Cows", "Mooooooove!", 8, 6, "cow", "{active_effects:[{id:\"minecraft:slow_falling\",amplifier:0b,duration:300}]}", 14);
		rain("fish", "Fishy Weather", "Blub blub", 10, 3, "cod", "", 12);
		rain("puffer", "Spiky Rain", "Pufferfish. Ouch.", 8, 6, "pufferfish", "", 12);
		rain("arrows", "Arrow Storm", "Find a roof!", 12, 2, "arrow", "{Motion:[0.0,-1.0,0.0],pickup:0b}", 16);
		rain("fireballs", "Meteor Shower", "The sky is falling", 10, 14, "fireball", "{Motion:[0.0,-0.6,0.0],acceleration_power:0.05,ExplosionPower:1}", 24);
		rain("tnt_rain", "TNT Rain", "Hold an umbrella?", 6, 12, "tnt", "{fuse:60s}", 16);
		rain("xp", "XP Rain", "Free levels!", 10, 3, "experience_orb", "{Value:7}", 8);
		rain("money", "Money Rain", "Emeralds from heaven", 6, 8, "item", "{Item:{id:\"minecraft:emerald\",count:1}}", 8);
		rain("potatoes", "Potato Rain", "Po-tay-toes", 10, 3, "item", "{Item:{id:\"minecraft:poisonous_potato\",count:1}}", 8);
		rain("fireworks", "Firework Show", "Ooooh! Aaaah!", 12, 20, "firework_rocket", "{LifeTime:22,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,components:{\"minecraft:fireworks\":{flight_duration:1b,explosions:[{shape:\"large_ball\",colors:[I;16711680,65280,255],has_twinkle:1b}]}}}}", 1);
		rain("slimes", "Slime Rain", "Splat!", 6, 10, "slime", "{Size:1}", 10);

		// ---------- your body ----------
		effect("bunny_legs", "Bunny Legs", "You can jump over houses", 30, "jump_boost", 7);
		effect("hungry", "I'm Starving", "Where did all your food go?", 25, "hunger", 25);
		effect("poison", "Bad Sushi", "You shouldn't have eaten that", 10, "poison", 1);
		effect("wither", "Withering Away", "Your hearts are turning black", 8, "wither", 1);
		effect("floaty", "Balloon Mode", "Up, up and away", 8, "levitation", 1);
		effect("invisible", "Now You See Me", "Now you don't", 30, "invisibility", 0);
		effect("haste", "Super Miner", "Dig dig dig dig!", 30, "haste", 20);
		effect("weak", "Noodle Arms", "You hit like a chicken", 30, "weakness", 3);
		effect("fireproof", "Fire Friend", "Lava? What lava?", 30, "fire_resistance", 0);
		body("heavy", "Stuck To The Ground", "You can't jump at all", 25, "jump_strength", -1, 0);
		body("long_arms", "Long Arms", "You can reach everything", 30, "block_interaction_range", 5, 5);
		body("short_arms", "T-Rex Arms", "You can't reach anything", 25, "block_interaction_range", -0.6, -0.15);
		body("knockback", "Home Run", "Hit something. Watch it fly.", 30, "attack_knockback", 8, 8, "add_value");
		body("steps", "Giant Steps", "You can walk up walls", 30, "step_height", 3, 2, "add_value");
		body("glass_heart", "Glass Heart", "You only have 3 hearts", 25, "max_health", -0.7, -0.1);
		body("bouncy_fall", "Paper Bones", "Falling hurts a lot more", 30, "fall_damage_multiplier", 3, 4);

		// ---------- your stuff ----------
		world("clothes", "Where Are My Clothes?", "Your armor fell off", 0).guests().start(s -> {
			Inventory inv = s.player().getInventory();
			for (int i = 36; i < 40; i++) { Compat.drop(s.player(), inv.getItem(i).copy()); inv.setItem(i, ItemStack.EMPTY); }
			s.sound("item.armor.equip_leather", 1, 0.6f);
		});
		world("mystery", "Mystery Item", "It could be anything!", 0).guests().start(s -> {
			List<Identifier> all = new ArrayList<>(BuiltInRegistries.ITEM.keySet());
			s.cmd("give @s " + all.get(Srv.RANDOM.nextInt(all.size())));
			s.sound("entity.experience_orb.pickup", 1, 1);
		});
		world("sword", "Big Sword", "Named by chat", 0).guests().start(s -> s.cmd("give @s minecraft:diamond_sword[minecraft:custom_name=\"Chat's Sword\",minecraft:enchantments={\"minecraft:sharpness\":5},minecraft:max_damage=60]"));
		world("snacks", "Snack Time", "So much cake", 0).guests().start(s -> { for (String f : new String[] {"cake 2", "cookie 32", "pumpkin_pie 8", "golden_carrot 16"}) s.cmd("give @s minecraft:" + f); });
		world("junk", "Garbage Day", "Your pockets are full of junk", 0).guests().start(s -> { for (String f : new String[] {"stick", "rotten_flesh", "wheat_seeds", "dead_bush", "poisonous_potato", "flint"}) s.cmd("give @s minecraft:" + f + " " + (8 + s.level * 28)); });

		// ---------- the world around you ----------
		TempBlocks box = new TempBlocks();
		world("box", "I'm In A Box", "Break out or wait", 12).guests().start(s -> {
			box.begin(s.world());
			BlockPos c = s.player().blockPosition();
			BlockState wall = (s.level == 0 ? Blocks.GLASS : s.level == 1 ? Blocks.IRON_BLOCK : Blocks.OBSIDIAN).defaultBlockState();
			for (int x = -2; x <= 2; x++) for (int y = -1; y <= 3; y++) for (int z = -2; z <= 2; z++)
				if ((Math.abs(x) == 2 || Math.abs(z) == 2 || y == -1 || y == 3) && s.world().getBlockState(c.offset(x, y, z)).isAir()) box.put(c.offset(x, y, z), wall);
			s.sound("block.glass.place", 1, 0.6f);
		}).stop(s -> box.clear());
		TempBlocks pit = new TempBlocks();
		int[] rim = new int[1];
		world("pit", "Mind The Gap", "The floor opened up", 12).guests().start(s -> {
			pit.begin(s.world());
			BlockPos c = s.player().blockPosition();
			rim[0] = c.getY();
			int deep = 8 + s.level * 8;
			for (int y = -1; y >= -deep; y--) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
				if (c.getY() + y > s.world().getMinY() + 1) pit.put(c.offset(x, y, z), Blocks.AIR.defaultBlockState());
		}).stop(s -> {
			ServerPlayer p = s.player(); // lift them out first, or they would end up inside the ground
			if (p != null && pit.holds(p.blockPosition())) p.teleportTo(p.getX(), rim[0], p.getZ());
			pit.clear();
		});
		trail("gold", "The Golden Touch", "Everything you step on turns to gold (not really)", s -> Blocks.GOLD_BLOCK.defaultBlockState());
		trail("hot_feet", "Hot Feet", "Don't stand still!", s -> Blocks.MAGMA_BLOCK.defaultBlockState());
		trail("sticky_feet", "Sticky Feet", "Honey everywhere", s -> Blocks.SOUL_SAND.defaultBlockState());
		trail("disco_floor", "Disco Floor", "Dance!", s -> BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(List.of("red", "yellow", "lime", "blue", "pink").get(Srv.RANDOM.nextInt(5)) + "_concrete")).defaultBlockState());
		world("morning", "Good Morning!", "Rise and shine", 0).overworld().guests().start(s -> s.cmd("time set day"));
		world("storm", "Stormy Weather", "Get inside!", 0).overworld().guests().start(s -> s.cmd("weather thunder"));
		world("slow_time", "Slow Motion", "Eeeeeveeeeryyyythiiiing iiiis slooooow", 10).start(s -> s.cmd("tick rate " + (10 - s.level * 3))).stop(s -> s.cmd("tick rate 20"));
		world("fast_time", "Fast Forward", "Who is holding the button?", 30).start(s -> s.cmd("tick rate " + (35 + s.level * 15))).stop(s -> s.cmd("tick rate 20"));
		world("kaboom", "Launch Pad", "Three... two... one...", 4).tick((s, t) -> {
			if (t < 60 && t % 20 == 0) s.sound("block.note_block.hat", 1, 1);
			if (t == 60) {
				s.effect("levitation", 1, 60 + s.level * 40);
				s.effect("resistance", 15, 3);
				s.sound("entity.generic.explode", 1, 1);
				s.cmd("particle minecraft:explosion ~ ~ ~ 1 0 1 0 10");
			}
		});

		// ---------- your controls ----------
		flag("backwards", "Backwards Legs", "W is S and A is D", 30, on -> ClientFx.backwards = on);
		flag("run_forrest", "Can't Stop Running", "Run, Forrest, run!", 25, on -> ClientFx.running = on);
		flag("sneaky", "Sneaky Sneaky", "You can only sneak", 25, on -> ClientFx.sneaking = on);
		flag("wobble", "Wobbly Legs", "You can't walk straight", 30, on -> ClientFx.wobble = on);
		flag("spinning", "You Spin Me Round", "Right round, baby", 20, on -> ClientFx.spin = on);
		flag("hotbar", "Slippery Hotbar", "Your hand keeps switching", 30, on -> ClientFx.hotbar = on);

		// ---------- your screen ----------
		flag("ads", "Annoying Pop-ups", "Congratulations! You won!", 25, on -> ClientFx.ads = on);
		flag("censored", "CENSORED", "You're not allowed to see that", 25, on -> ClientFx.censored = on);
		flag("old_tv", "Old TV", "Grandma's television", 30, on -> ClientFx.oldTv = on);
		flag("movie", "Movie Mode", "Very cinematic", 30, on -> ClientFx.movie = on);
		flag("battery", "Low Battery", "Please plug in your Minecraft", 25, on -> ClientFx.battery = on);
		flag("boo", "BOO!", "Did that scare you?", 6, on -> ClientFx.boo = on);
		flag("fake_death", "You Died! (Not Really)", "Gotcha", 5, on -> ClientFx.fakeDeath = on);
		flag("countdown", "Something Is Coming...", "Ten... nine... eight...", 14, on -> ClientFx.countdown = on ? 280 : 0);
		flag("snow_screen", "Snow On My Screen", "Somebody wipe it off", 30, on -> ClientFx.snow = on);
		flag("w_chat", "W CHAT", "WWWWWWWWWWWWW", 20, on -> ClientFx.wChat = on);
	}

	private static void mobs(String id, String name, String blurb, int count, String entity, String nbt, String sound) {
		world(id, name, blurb, 0).monsters().start(s -> {
			for (int i = 0; i < s.n(count); i++) s.monster(entity, nbt, 5, 12);
			s.sound(sound, 1, 1);
		});
	}

	private static void animals(String id, String name, String blurb, int count, String entity, String nbt) {
		world(id, name, blurb, 0).guests().start(s -> { for (int i = 0; i < s.n(count); i++) s.summonNear(entity, nbt, 2, 8); });
	}

	private static void rain(String id, String name, String blurb, int seconds, int every, String entity, String nbt, int high) {
		world(id, name, blurb, seconds).tick((s, t) -> {
			if (t % Math.max(id.equals("fireworks") ? 10 : 1, every / (1 + s.level)) == 0) s.rain(entity, nbt, 6, high);
		});
	}

	private static void effect(String id, String name, String blurb, int seconds, String effect, int power) {
		world(id, name, blurb, seconds).guests().start(s -> s.effect(effect, s.secs(seconds), power + (power == 0 ? 0 : s.level * Math.max(1, power / 2))));
	}

	private static void body(String id, String name, String blurb, int seconds, String attribute, double much, double perLevel) { body(id, name, blurb, seconds, attribute, much, perLevel, "add_multiplied_total"); }
	private static void body(String id, String name, String blurb, int seconds, String attribute, double much, double perLevel, String how) {
		world(id, name, blurb, seconds).guests().start(s -> s.modifier(attribute, id, much + perLevel * s.level, how)).stop(s -> s.clearModifier(attribute, id));
		BODY.put(id, attribute);
	}

	/** Blocks under your feet change as you walk, and go back when it ends. */
	private static void trail(String id, String name, String blurb, java.util.function.Function<Srv, BlockState> what) {
		TempBlocks blocks = new TempBlocks();
		world(id, name, blurb, 20).guests().start(s -> blocks.begin(s.world())).tick((s, t) -> {
			BlockPos under = s.player().blockPosition().above(-1);
			for (int x = -s.level; x <= s.level; x++) for (int z = -s.level; z <= s.level; z++) {
				BlockPos at = under.offset(x, 0, z);
				if (s.world().getBlockState(at).isRedstoneConductor(s.world(), at) && !blocks.holds(at)) blocks.put(at, what.apply(s));
			}
		}).stop(s -> blocks.clear());
	}

	private static void flag(String id, String name, String blurb, int seconds, java.util.function.Consumer<Boolean> set) {
		screen(id, name, blurb, seconds).start(s -> set.accept(true)).stop(s -> set.accept(false));
	}

	/** Monsters that come along with the friendly events in super chaos and donate chaos. */
	static void uninvitedGuests(Srv s) {
		String[] who = {"zombie", "skeleton", "spider", "creeper", "vindicator", "witch", "husk", "silverfish"};
		for (int i = 0; i < (s.level == 1 ? 6 : 20); i++) {
			String m = who[Srv.RANDOM.nextInt(who.length)];
			String hand = switch (m) { case "skeleton" -> "bow"; case "vindicator" -> "iron_axe"; default -> ""; };
			s.monster(m, hand.isEmpty() ? "" : "{equipment:{mainhand:{id:\"minecraft:" + hand + "\",count:1}}}", 6, 14);
		}
		s.sound("entity.wither.spawn", 0.5f, 1.4f);
	}

	/** Finds the event someone typed, like "letter chunk", "do the tsunami" or "zombies". Null if there is none. */
	public static ChaosEvent find(String text) {
		String t = simple(text);
		ChaosEvent best = null;
		int length = 2;
		for (ChaosEvent e : ALL) for (String name : new String[] {simple(e.name), simple(e.id), ALSO.getOrDefault(e.id, "")}) for (String n : name.split(","))
			if (n.length() > length && t.contains(n)) { best = e; length = n.length(); }
		return best;
	}

	private static String simple(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""); }

	private static final Map<String, String> ALSO = Map.ofEntries(
			Map.entry("water_flow", "tsunami,flood"), Map.entry("zombie_party", "zombies,zombie"), Map.entry("creepers", "creepers,creeper,awman"), Map.entry("tnt", "tnt,gift"),
			Map.entry("where_block", "inventory"), Map.entry("mouse", "slowmouse"), Map.entry("leave_me", "trader,salesman"), Map.entry("lights", "dark,blind"), Map.entry("moon", "moon"),
			Map.entry("lightning", "lightning,zeus"), Map.entry("skeletons", "skeleton"), Map.entry("spiders", "spider"), Map.entry("babies", "babyzombie"), Map.entry("warden", "warden"),
			Map.entry("jumping", "jumping"), Map.entry("ice_floor", "ice"), Map.entry("fireballs", "meteor,fireball"), Map.entry("blazes", "blaze"), Map.entry("witches", "witch"),
			Map.entry("glasses", "blurry,blur"), Map.entry("take_control", "takecontrol,control"), Map.entry("night", "night"), Map.entry("phantoms", "phantom"), Map.entry("anvils", "anvil"));

	private static void clearGravity(Srv s) {
		s.clearModifier("gravity", "gravity");
		s.clearModifier("fall_damage_multiplier", "fall");
	}

	/** Undoes anything a crash or a quit in the middle of an event could have left on the player. */
	public static void cleanUp(Srv s) {
		clearGravity(s);
		s.clearModifier("scale", "tiny");
		s.clearModifier("scale", "giant");
		BODY.forEach((name, attribute) -> s.clearModifier(attribute, name));
		s.cmd("tick rate 20");
		s.cmd("kill @e[type=minecraft:warden,tag=sc_warden]");
		s.cmd("kill @e[tag=streamchaos]");
	}

	public static ChaosEvent byId(String id) {
		for (ChaosEvent e : ALL) if (e.id.equals(id)) return e;
		return null;
	}
}
