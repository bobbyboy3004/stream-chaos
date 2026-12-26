package com.bobbyboy.streamchaos.events;

import com.bobbyboy.streamchaos.ClientFx;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/** A letter appears. When time runs out, your chunk vanishes except for blocks starting with that letter. */
final class LetterChunk {
	static final int LAYERS = 12;
	private int countdown = 300, reach;
	// No updates and no drops: otherwise one vanishing chunk would leave thousands of items behind.
	private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE_AND_SKIP_CALLBACKS_AND_DROPS;

	private char letter;
	private int chunkX, chunkZ, top;
	private ServerWorld world;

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
			ServerPlayerEntity p = s.player();
			world = s.world();
			chunkX = p.getBlockPos().getX() & ~15;
			chunkZ = p.getBlockPos().getZ() & ~15;
			top = Math.min(world.getTopYInclusive(), p.getBlockPos().getY() + (reach == 0 ? 400 : 60));
			ClientFx.letter = "";
			BlockPos feet = BlockPos.ofFloored(p.getX(), p.getY() - 0.2, p.getZ());
			boolean safe = first(world.getBlockState(feet).getBlock()) == letter;
			p.sendMessage(safe ? Text.literal("You found a " + letter + " block!").formatted(Formatting.GREEN)
					: Text.literal("That's not a " + letter + " block...").formatted(Formatting.RED), true);
			s.sound("entity.generic.explode", 1, 0.8f);
		}
		if (world == null) return;
		for (int n = 0; n < (reach == 0 ? LAYERS : 5) && top >= world.getBottomY(); n++, top--)
			for (int x = -16 * reach; x < 16 + 16 * reach; x++) for (int z = -16 * reach; z < 16 + 16 * reach; z++) {
				BlockPos pos = new BlockPos(chunkX + x, top, chunkZ + z);
				BlockState state = world.getBlockState(pos);
				if (!state.isAir() && !keep(state) && first(state.getBlock()) != letter)
					world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
			}
	}

	void stop(Srv s) { ClientFx.letter = ""; ClientFx.letterTicks = 0; world = null; }

	/** Bedrock stays so your items don't fall into the void, and portals stay so a world can still be beaten. */
	private static boolean keep(BlockState s) {
		return s.isOf(Blocks.BEDROCK) || s.isOf(Blocks.END_PORTAL_FRAME) || s.isOf(Blocks.END_PORTAL) || s.isOf(Blocks.END_GATEWAY);
	}

	private static char first(Block b) {
		String name = b.getName().getString();
		return name.isEmpty() ? '?' : Character.toUpperCase(name.charAt(0));
	}

	/** Only picks letters you can really reach: blocks close by, or blocks in your inventory. */
	private static char pick(Srv s) {
		ServerWorld w = s.world();
		BlockPos c = s.player().getBlockPos();
		Set<Character> letters = new TreeSet<>();
		int cx = c.getX() & ~15, cz = c.getZ() & ~15;
		for (int x = cx; x < cx + 16; x++) for (int z = cz; z < cz + 16; z++) for (int y = c.getY() - 5; y <= c.getY() + 4; y++) {
			BlockPos p = new BlockPos(x, y, z);
			BlockState b = w.getBlockState(p);
			if (!b.isAir() && !keep(b) && b.isSolidBlock(w, p) && w.getBlockState(p.up()).getCollisionShape(w, p.up()).isEmpty()) letters.add(first(b.getBlock()));
		}
		PlayerInventory inv = s.player().getInventory();
		for (int i = 0; i < inv.size(); i++) {
			ItemStack stack = inv.getStack(i);
			if (stack.getItem() instanceof BlockItem item && item.getBlock().getDefaultState().isSolidBlock(w, c)) letters.add(first(item.getBlock()));
		}
		letters.removeIf(l -> !Character.isLetterOrDigit(l));
		return letters.isEmpty() ? 'S' : new ArrayList<>(letters).get(Srv.RANDOM.nextInt(letters.size()));
	}
}
