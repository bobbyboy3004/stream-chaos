package com.bobbyboy.streamchaos.events;

import com.google.gson.*;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;

/** Hides an inventory in a file inside the world folder, so items survive a crash, a quit or a death. */
public final class InventoryVault {
	static volatile boolean hiding;

	private static Path file(MinecraftServer server, ServerPlayerEntity p) {
		return server.getSavePath(WorldSavePath.ROOT).resolve("streamchaos_items_" + p.getUuidAsString() + ".json");
	}

	static void hide(Srv s) {
		ServerPlayerEntity p = s.player();
		Path file = file(s.server, p);
		if (Files.exists(file)) giveBack(s.server, p);
		DynamicOps<JsonElement> ops = s.server.getRegistryManager().getOps(JsonOps.INSTANCE);
		PlayerInventory inv = p.getInventory();
		JsonArray saved = new JsonArray();
		for (int i = 0; i < inv.size(); i++) {
			if (inv.getStack(i).isEmpty()) continue;
			JsonObject o = new JsonObject();
			o.addProperty("slot", i);
			o.add("item", (JsonElement) ItemStack.CODEC.encodeStart(ops, inv.getStack(i)).getOrThrow());
			saved.add(o);
		}
		try {
			Files.writeString(file, saved.toString());
		} catch (IOException e) {
			throw new IllegalStateException("Could not back up the inventory, so it was left alone", e);
		}
		hiding = true;
		for (int i = 0; i < inv.size(); i++) inv.setStack(i, ItemStack.EMPTY);
	}

	/** Called often: gives items back as soon as the event is over and the player is alive. */
	public static void check(MinecraftServer server, ServerPlayerEntity p) {
		if (!hiding && p.isAlive() && Files.exists(file(server, p))) giveBack(server, p);
	}

	private static void giveBack(MinecraftServer server, ServerPlayerEntity p) {
		Path file = file(server, p);
		try {
			DynamicOps<JsonElement> ops = server.getRegistryManager().getOps(JsonOps.INSTANCE);
			JsonArray saved = JsonParser.parseString(Files.readString(file)).getAsJsonArray();
			ItemStack[] stacks = new ItemStack[saved.size()];
			for (int i = 0; i < stacks.length; i++)
				stacks[i] = (ItemStack) ItemStack.CODEC.parse(ops, saved.get(i).getAsJsonObject().get("item")).getOrThrow();
			Files.delete(file); // everything was read fine, so hand it over exactly once
			PlayerInventory inv = p.getInventory();
			for (int i = 0; i < stacks.length; i++) {
				int slot = saved.get(i).getAsJsonObject().get("slot").getAsInt();
				if (slot < inv.size() && inv.getStack(slot).isEmpty()) inv.setStack(slot, stacks[i]);
				else inv.offerOrDrop(stacks[i]);
			}
		} catch (Exception e) {
			System.err.println("[Stream Chaos] Could not return the inventory. It is still saved in " + file + ": " + e);
			hiding = true; // stop trying every second; it tries again next time the world opens
		}
	}

	public static void worldOpened() { hiding = false; }
}
