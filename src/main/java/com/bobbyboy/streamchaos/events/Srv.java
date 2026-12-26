package com.bobbyboy.streamchaos.events;

import java.util.Random;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Helper handed to events that change the world. Only used on the server thread. */
public final class Srv {
	public static final Random RANDOM = new Random();
	/** Test runs turn this on so that a command with a typo shows up in the log. */
	public static boolean loud;
	public final MinecraftServer server;
	public final UUID uuid;

	public Srv(MinecraftServer server, UUID uuid) { this.server = server; this.uuid = uuid; }

	/** Null while the player is offline. */
	public ServerPlayerEntity player() { return server.getPlayerManager().getPlayer(uuid); }
	public ServerWorld world() { return (ServerWorld) player().getEntityWorld(); }

	/** Runs a command as the server, standing where the player is. Works even when cheats are off. */
	public void cmd(String command) {
		server.getCommandManager().parseAndExecute(loud ? server.getCommandSource() : server.getCommandSource().withSilent(), "execute as " + uuid + " at @s run " + command);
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

	/** A safe place to stand near the player, on the same level if they are in a cave. */
	public BlockPos spotNear(int min, int max) {
		BlockPos c = player().getBlockPos();
		ServerWorld w = world();
		for (int tries = 0; tries < 40; tries++) {
			double angle = RANDOM.nextDouble() * Math.PI * 2, far = min + RANDOM.nextDouble() * (max - min);
			int x = c.getX() + (int) Math.round(Math.cos(angle) * far), z = c.getZ() + (int) Math.round(Math.sin(angle) * far);
			for (int dy = 0; dy <= 14; dy++) {
				int y = c.getY() + (dy % 2 == 0 ? dy / 2 : -(dy + 1) / 2);
				if (w.getBlockState(new BlockPos(x, y - 1, z)).isSolidBlock(w, new BlockPos(x, y - 1, z)) && open(w, new BlockPos(x, y, z)) && open(w, new BlockPos(x, y + 1, z)))
					return new BlockPos(x, y, z);
			}
		}
		return c;
	}

	private static boolean open(ServerWorld w, BlockPos p) {
		BlockState s = w.getBlockState(p);
		return s.getCollisionShape(w, p).isEmpty() && s.getFluidState().isEmpty();
	}
}
