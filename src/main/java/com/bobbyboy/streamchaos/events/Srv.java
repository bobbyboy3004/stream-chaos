package com.bobbyboy.streamchaos.events;

import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Helper handed to events that change the world. Only used on the server thread. */
public final class Srv {
	public static final Random RANDOM = new Random();
	/** Test runs turn this on so that a command with a typo shows up in the log. */
	public static boolean loud;
	public final MinecraftServer server;
	public final UUID uuid;

	/** 0 is normal, 1 is super chaos, 2 is donate chaos. */
	public final int level;
	/** The robot test reads this to check every command for typos. */
	public static final java.util.Set<String> USED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public Srv(MinecraftServer server, UUID uuid) { this(server, uuid, 0); }
	public Srv(MinecraftServer server, UUID uuid, int level) { this.server = server; this.uuid = uuid; this.level = level; }

	/** How many things to spawn. Harder levels get many more, with a limit so the game doesn't freeze. */
	public int n(int normal) { return level == 0 ? normal : Math.min(level == 1 ? 40 : 80, normal * (level == 1 ? 3 : 10)); }
	/** How strong an effect is. */
	public int amp(int normal) { return normal + level * 2; }
	/** Seconds, matching how much longer the whole event lasts. */
	public int secs(int normal) { return normal * (2 + level) / 2; }

	/** Null while the player is offline. */
	public ServerPlayer player() { return server.getPlayerList().getPlayer(uuid); }
	public ServerLevel world() { return (ServerLevel) player().level(); }

	/** Runs a command as the server, standing where the player is. Works even when cheats are off. */
	public void cmd(String command) {
		if (loud) USED.add(command);
		server.getCommands().performPrefixedCommand(loud ? server.createCommandSourceStack() : server.createCommandSourceStack().withSuppressedOutput(), "execute as " + uuid + " at @s run " + command);
	}

	public void effect(String id, int seconds, int level) { cmd("effect give @s minecraft:" + id + " " + seconds + " " + level + " true"); }
	public void sound(String id, float volume, float pitch) { cmd("playsound minecraft:" + id + " master @s ~ ~ ~ " + volume + " " + pitch); }

	public void modifier(String attribute, String name, double value, String how) {
		clearModifier(attribute, name);
		cmd("attribute @s minecraft:" + attribute + " modifier add streamchaos:" + name + " " + value + " " + how);
	}
	public void clearModifier(String attribute, String name) {
		cmd("attribute @s minecraft:" + attribute + " modifier remove streamchaos:" + name);
	}

	public void summonNear(String entity, String nbt, int min, int max) {
		BlockPos p = spotNear(min, max);
		cmd("summon minecraft:" + entity + " " + (p.getX() + 0.5) + " " + p.getY() + " " + (p.getZ() + 0.5) + (nbt.isEmpty() ? "" : " " + nbt));
	}

	/** An enemy. In super chaos they are fast, and in donate chaos they also hit harder and are tougher. */
	public void monster(String entity, String nbt, int min, int max) {
		if (level > 0) {
			String powers = "active_effects:[{id:\"minecraft:speed\",amplifier:" + level + "b,duration:2400}"
					+ (level > 1 ? ",{id:\"minecraft:strength\",amplifier:1b,duration:2400},{id:\"minecraft:resistance\",amplifier:1b,duration:2400}" : "") + "]";
			nbt = nbt.isEmpty() ? "{" + powers + "}" : nbt.substring(0, nbt.length() - 1) + "," + powers + "}";
		}
		summonNear(entity, nbt, min, max);
	}

	/** Drops something from the sky around the player. */
	public void rain(String entity, String nbt, double wide, int high) {
		cmd("summon minecraft:" + entity + String.format(java.util.Locale.ROOT, " ~%.1f ~%d ~%.1f", (RANDOM.nextDouble() * 2 - 1) * wide, high, (RANDOM.nextDouble() * 2 - 1) * wide) + (nbt.isEmpty() ? "" : " " + nbt));
	}

	/** A safe place to stand near the player, on the same level if they are in a cave. */
	public BlockPos spotNear(int min, int max) {
		BlockPos c = player().blockPosition();
		ServerLevel w = world();
		for (int tries = 0; tries < 40; tries++) {
			double angle = RANDOM.nextDouble() * Math.PI * 2, far = min + RANDOM.nextDouble() * (max - min);
			int x = c.getX() + (int) Math.round(Math.cos(angle) * far), z = c.getZ() + (int) Math.round(Math.sin(angle) * far);
			for (int dy = 0; dy <= 14; dy++) {
				int y = c.getY() + (dy % 2 == 0 ? dy / 2 : -(dy + 1) / 2);
				if (w.getBlockState(new BlockPos(x, y - 1, z)).isRedstoneConductor(w, new BlockPos(x, y - 1, z)) && open(w, new BlockPos(x, y, z)) && open(w, new BlockPos(x, y + 1, z)))
					return new BlockPos(x, y, z);
			}
		}
		return c;
	}

	private static boolean open(ServerLevel w, BlockPos p) {
		BlockState s = w.getBlockState(p);
		return s.getCollisionShape(w, p).isEmpty() && s.getFluidState().isEmpty();
	}
}
