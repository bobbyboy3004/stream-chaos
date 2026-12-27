package com.bobbyboy.streamchaos.events;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A wall of water that chases the player. It remembers every block it places and takes them all back at the end. */
public final class Tsunami {
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;
	private double speed = 0.25; // 5 blocks a second: walking gets you caught, sprinting saves you
	private int wide = 9, tall = 6;

	private static volatile Tsunami running;
	/** What is placed right now, and every spot that was ever used. */
	private final Set<Long> water = new HashSet<>(), touched = new HashSet<>();
	private ServerLevel world;
	private double x, z, dx, dz, baseY;

	void start(Srv s) {
		clear();
		ServerPlayer p = s.player();
		world = s.world();
		speed = 0.25 + s.level * 0.04;
		wide = 9 + s.level * 4;
		tall = 6 + s.level * 4;
		double yaw = Math.toRadians(p.getYRot());
		dx = -Math.sin(yaw);
		dz = Math.cos(yaw);
		x = p.getX() - dx * 24;
		z = p.getZ() - dz * 24;
		baseY = p.getY();
		running = this;
		s.sound("entity.lightning_bolt.thunder", 1, 0.5f);
	}

	void tick(Srv s, int t) {
		ServerPlayer p = s.player();
		if (world == null || s.world() != world) { clear(); return; } // changed dimension: they got away
		double tx = p.getX() - x, tz = p.getZ() - z, far = Math.sqrt(tx * tx + tz * tz);
		if (far > 0.5) {
			dx = dx * 0.9 + tx / far * 0.1;
			dz = dz * 0.9 + tz / far * 0.1;
			double len = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
			dx /= len;
			dz /= len;
		}
		x += dx * speed;
		z += dz * speed;
		baseY += (p.getY() - baseY) * 0.05;
		if (t % 3 == 0) move();
		if (water.contains(p.blockPosition().asLong()) || water.contains(p.blockPosition().above().asLong())) {
			p.push(dx * 0.09, 0.02, dz * 0.09);
			p.hurtMarked = true; // tells the game to send the push to the player
		}
		if (t % 10 == 0) {
			s.cmd(String.format(Locale.ROOT, "particle minecraft:splash %.2f %.2f %.2f 5 2 5 0.2 120", x, baseY + 4, z));
			s.cmd(String.format(Locale.ROOT, "playsound minecraft:block.water.ambient master @s %.2f %.2f %.2f 3 0.5", x, baseY, z));
		}
	}

	/** True for water that belongs to the wave. */
	public static boolean owns(ServerLevel world, BlockPos pos) {
		Tsunami t = running;
		return t != null && t.world == world && t.water.contains(pos.asLong());
	}

	private void move() {
		Set<Long> want = new HashSet<>();
		for (double side = -wide; side <= wide; side += 0.5) for (double back = 0; back <= 5; back += 0.5) {
			int bx = (int) Math.floor(x - dx * back - dz * side), bz = (int) Math.floor(z - dz * back + dx * side);
			int height = tall - (int) (Math.abs(side) / 3) - (back < 1 ? 2 : 0) - (back > 3 ? 1 : 0);
			for (int y = -4; y < height; y++) want.add(BlockPos.asLong(bx, (int) Math.floor(baseY) + y, bz));
		}
		water.removeIf(l -> {
			if (want.contains(l)) return false;
			remove(BlockPos.of(l));
			return true;
		});
		BlockState source = Blocks.WATER.defaultBlockState();
		for (long l : want) {
			BlockPos pos = BlockPos.of(l);
			if (!water.contains(l) && !world.isOutsideBuildHeight(pos) && world.getBlockState(pos).isAir()) {
				water.add(l);
				touched.add(l);
				world.setBlock(pos, source, QUIET);
			}
		}
	}

	private void remove(BlockPos pos) {
		if (world.getBlockState(pos).is(Blocks.WATER)) world.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
	}

	/** Takes back all of the wave, then lets any real river or lake beside it settle again. */
	void clear() {
		if (world != null) {
			for (long l : water) remove(BlockPos.of(l));
			for (long l : touched) {
				BlockPos pos = BlockPos.of(l);
				for (Direction d : Direction.values())
					if (world.getBlockState(pos.relative(d)).is(Blocks.WATER)) { world.updateNeighborsAt(pos, Blocks.AIR); break; }
			}
		}
		running = null;
		water.clear();
		touched.clear();
		world = null;
	}
}
