package com.bobbyboy.streamchaos.events;

import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.ClientFx;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A letter appears. When time runs out, your chunk vanishes except for blocks starting with that letter. */
final class LetterChunk {
	static final int LAYERS = 12;
	private int countdown = 300, reach;
	// No updates and no drops: otherwise one vanishing chunk would leave thousands of items behind.
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

	private char letter;
	private int chunkX, chunkZ, top;
	private ServerLevel world;

	void start(Srv s) {
		countdown = s.level == 0 ? 300 : s.level == 1 ? 200 : 140; // less time to find it
		reach = s.level; // harder levels also take the chunks around you
		letter = pick(s);
		world = null;
		ClientFx.letter = String.valueOf(letter);
		ClientFx.letterTicks = countdown;
		s.sound("block.note_block.pling", 1, 0.7f);
	}

	void tick(Srv s, int t) {
		if (t < countdown) {
			ClientFx.letterTicks = countdown - t;
			if (t > countdown - 100 && t % 20 == 0) s.sound("block.note_block.hat", 1, 1.5f);
			return;
		}
		if (t == countdown) {
			ServerPlayer p = s.player();
			world = s.world();
			chunkX = p.blockPosition().getX() & ~15;
			chunkZ = p.blockPosition().getZ() & ~15;
			top = Math.min(world.getMaxY(), p.blockPosition().getY() + (reach == 0 ? 400 : 60));
			ClientFx.letter = "";
			BlockPos feet = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
			boolean safe = first(world.getBlockState(feet).getBlock()) == letter;
			Compat.overlay(p, safe ? Component.literal("You found a " + letter + " block!").withStyle(ChatFormatting.GREEN)
					: Component.literal("That's not a " + letter + " block...").withStyle(ChatFormatting.RED));
			s.sound("entity.generic.explode", 1, 0.8f);
		}
		if (world == null) return;
		for (int n = 0; n < (reach == 0 ? LAYERS : 5) && top >= world.getMinY(); n++, top--)
			for (int x = -16 * reach; x < 16 + 16 * reach; x++) for (int z = -16 * reach; z < 16 + 16 * reach; z++) {
				BlockPos pos = new BlockPos(chunkX + x, top, chunkZ + z);
				BlockState state = world.getBlockState(pos);
				if (!state.isAir() && !keep(state) && first(state.getBlock()) != letter)
					world.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
			}
	}

	void stop(Srv s) { ClientFx.letter = ""; ClientFx.letterTicks = 0; world = null; }

	/** Bedrock stays so your items don't fall into the void, and portals stay so a world can still be beaten. */
	private static boolean keep(BlockState s) {
		return s.is(Blocks.BEDROCK) || s.is(Blocks.END_PORTAL_FRAME) || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY);
	}

	private static char first(Block b) {
		String name = b.getName().getString();
		return name.isEmpty() ? '?' : Character.toUpperCase(name.charAt(0));
	}

	/** Only picks letters you can really reach: blocks close by, or blocks in your inventory. */
	private static char pick(Srv s) {
		ServerLevel w = s.world();
		BlockPos c = s.player().blockPosition();
		Set<Character> letters = new TreeSet<>();
		int cx = c.getX() & ~15, cz = c.getZ() & ~15;
		for (int x = cx; x < cx + 16; x++) for (int z = cz; z < cz + 16; z++) for (int y = c.getY() - 5; y <= c.getY() + 4; y++) {
			BlockPos p = new BlockPos(x, y, z);
			BlockState b = w.getBlockState(p);
			if (!b.isAir() && !keep(b) && b.isRedstoneConductor(w, p) && w.getBlockState(p.above()).getCollisionShape(w, p.above()).isEmpty()) letters.add(first(b.getBlock()));
		}
		Inventory inv = s.player().getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.getItem() instanceof BlockItem item && item.getBlock().defaultBlockState().isRedstoneConductor(w, c)) letters.add(first(item.getBlock()));
		}
		letters.removeIf(l -> !Character.isLetterOrDigit(l));
		return letters.isEmpty() ? 'S' : new ArrayList<>(letters).get(Srv.RANDOM.nextInt(letters.size()));
	}
}
