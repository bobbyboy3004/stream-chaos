package com.bobbyboy.streamchaos.events;

import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** A wall of water that chases the player. It remembers every block it places and takes them all back at the end. */
final class Tsunami {
	private static final int QUIET = Block.NOTIFY_LISTENERS | Block.FORCE_STATE_AND_SKIP_CALLBACKS_AND_DROPS | Block.SKIP_BLOCK_ADDED_CALLBACK;
	private static final double SPEED = 0.25; // 5 blocks a second: walking gets you caught, sprinting saves you

	private final Set<Long> water = new HashSet<>(), everything = new HashSet<>(), natural = new HashSet<>(), columns = new HashSet<>();
	private static final int REACH = 21, DEEP = 40, TALL = 14; // further than spilled water can get
	private ServerWorld world;
	private double x, z, dx, dz, baseY;

	void start(Srv s) {
		clear();
		ServerPlayerEntity p = s.player();
		world = s.world();
		double yaw = Math.toRadians(p.getYaw());
		dx = -Math.sin(yaw);
		dz = Math.cos(yaw);
		x = p.getX() - dx * 24;
		z = p.getZ() - dz * 24;
		baseY = p.getY();
		s.sound("entity.lightning_bolt.thunder", 1, 0.5f);
	}

	void tick(Srv s, int t) {
		ServerPlayerEntity p = s.player();
		if (world == null || s.world() != world) { clear(); return; } // changed dimension: they got away
		double tx = p.getX() - x, tz = p.getZ() - z, far = Math.sqrt(tx * tx + tz * tz);
		if (far > 0.5) {
			dx = dx * 0.9 + tx / far * 0.1;
			dz = dz * 0.9 + tz / far * 0.1;
			double len = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
			dx /= len;
			dz /= len;
		}
		x += dx * SPEED;
		z += dz * SPEED;
		baseY += (p.getY() - baseY) * 0.05;
		if (t % 3 == 0) move();
		if (water.contains(p.getBlockPos().asLong()) || water.contains(p.getBlockPos().up().asLong())) {
			p.addVelocity(dx * 0.09, 0.02, dz * 0.09);
			p.knockedBack = true; // tells the game to send the push to the player
		}
		if (t % 10 == 0) {
			s.cmd(String.format(Locale.ROOT, "particle minecraft:splash %.2f %.2f %.2f 5 2 5 0.2 120", x, baseY + 4, z));
			s.cmd(String.format(Locale.ROOT, "playsound minecraft:block.water.ambient master @s %.2f %.2f %.2f 3 0.5", x, baseY, z));
		}
	}

	/** Remembers rivers and lakes before the wave gets near them, so they are left alone. */
	private void lookAhead() {
		int cx = (int) Math.floor(x), cz = (int) Math.floor(z), cy = (int) Math.floor(baseY);
		for (int bx = cx - REACH; bx <= cx + REACH; bx++) for (int bz = cz - REACH; bz <= cz + REACH; bz++) {
			if (!columns.add(BlockPos.asLong(bx, 0, bz))) continue;
			for (int y = cy - DEEP; y <= cy + TALL; y++) {
				BlockPos pos = new BlockPos(bx, y, bz);
				if (world.getBlockState(pos).isOf(Blocks.WATER)) natural.add(pos.asLong());
			}
		}
	}

	private void move() {
		lookAhead();
		Set<Long> want = new HashSet<>();
		for (double side = -9; side <= 9; side += 0.5) for (double back = 0; back <= 5; back += 0.5) {
			int bx = (int) Math.floor(x - dx * back - dz * side), bz = (int) Math.floor(z - dz * back + dx * side);
			int height = 6 - (int) (Math.abs(side) / 3) - (back < 1 ? 2 : 0) - (back > 3 ? 1 : 0);
			for (int y = -4; y < height; y++) want.add(BlockPos.asLong(bx, (int) Math.floor(baseY) + y, bz));
		}
		water.removeIf(l -> {
			if (want.contains(l)) return false;
			remove(BlockPos.fromLong(l));
			return true;
		});
		BlockState source = Blocks.WATER.getDefaultState();
		for (long l : want) {
			BlockPos pos = BlockPos.fromLong(l);
			if (!water.contains(l) && !world.isOutOfHeightLimit(pos) && world.getBlockState(pos).isAir()) {
				world.setBlockState(pos, source, QUIET);
				water.add(l);
				everything.add(l);
			}
		}
	}

	private void remove(BlockPos pos) {
		if (world.getBlockState(pos).isOf(Blocks.WATER)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), QUIET);
	}

	/** Takes back all water, plus any that leaked out because something next to the wave changed. */
	void clear() {
		if (world != null) {
			for (long l : water) remove(BlockPos.fromLong(l));
			ArrayDeque<BlockPos> check = new ArrayDeque<>();
			for (long l : everything) check.add(BlockPos.fromLong(l));
			Set<Long> seen = new HashSet<>(everything);
			while (!check.isEmpty() && seen.size() < 60_000) {
				BlockPos pos = check.poll();
				BlockState here = world.getBlockState(pos);
				// Grass dies under the wave, which wakes the water up and makes it spill. Anything that wasn't there before goes.
				boolean leaked = here.isOf(Blocks.WATER) && !natural.contains(pos.asLong())
						&& (columns.contains(BlockPos.asLong(pos.getX(), 0, pos.getZ())) || !here.getFluidState().isStill());
				if (leaked) remove(pos);
				if (leaked || everything.contains(pos.asLong()))
					for (Direction d : Direction.values()) {
						BlockPos next = pos.offset(d);
						if (seen.add(next.asLong())) check.add(next);
					}
			}
		}
		water.clear();
		everything.clear();
		natural.clear();
		columns.clear();
		world = null;
	}
}
