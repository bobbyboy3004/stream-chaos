package com.bobbyboy.streamchaos.events;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Blocks that an event borrows. Everything goes back exactly how it was, and chests are never touched. */
final class TempBlocks {
	private static final int QUIET = Block.NOTIFY_LISTENERS | Block.FORCE_STATE_AND_SKIP_CALLBACKS_AND_DROPS;
	private final Map<Long, BlockState> before = new LinkedHashMap<>(), placed = new HashMap<>();
	private ServerWorld world;

	void begin(ServerWorld w) { clear(); world = w; }

	void put(BlockPos pos, BlockState state) {
		if (world == null || world.isOutOfHeightLimit(pos)) return;
		BlockState old = world.getBlockState(pos);
		if (old.hasBlockEntity() || old.equals(state) || !old.getFluidState().isEmpty()) return;
		before.putIfAbsent(pos.asLong(), old);
		placed.put(pos.asLong(), state);
		world.setBlockState(pos, state, QUIET);
	}

	boolean holds(BlockPos pos) { return before.containsKey(pos.asLong()); }

	/** Leaves a spot alone if the player changed it themselves in the meantime. */
	void clear() {
		if (world != null) before.forEach((l, old) -> {
			BlockPos pos = BlockPos.fromLong(l);
			if (world.getBlockState(pos).equals(placed.get(l))) world.setBlockState(pos, old, QUIET);
		});
		before.clear();
		placed.clear();
		world = null;
	}
}
