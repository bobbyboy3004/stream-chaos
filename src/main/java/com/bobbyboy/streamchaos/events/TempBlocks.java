package com.bobbyboy.streamchaos.events;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Blocks that an event borrows. Everything goes back exactly how it was, and chests are never touched. */
final class TempBlocks {
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	private final Map<Long, BlockState> before = new LinkedHashMap<>(), placed = new HashMap<>();
	private ServerLevel world;

	void begin(ServerLevel w) { clear(); world = w; }

	void put(BlockPos pos, BlockState state) {
		if (world == null || world.isOutsideBuildHeight(pos)) return;
		BlockState old = world.getBlockState(pos);
		if (old.hasBlockEntity() || old.equals(state) || !old.getFluidState().isEmpty()) return;
		before.putIfAbsent(pos.asLong(), old);
		placed.put(pos.asLong(), state);
		world.setBlock(pos, state, QUIET);
	}

	boolean holds(BlockPos pos) { return before.containsKey(pos.asLong()); }

	/** Leaves a spot alone if the player changed it themselves in the meantime. */
	void clear() {
		if (world != null) before.forEach((l, old) -> {
			BlockPos pos = BlockPos.of(l);
			if (world.getBlockState(pos).equals(placed.get(l))) world.setBlock(pos, old, QUIET);
		});
		before.clear();
		placed.clear();
		world = null;
	}
}
