package com.bobbyboy.streamchaos.compat;

import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Everything else that is different between Minecraft versions. */
public final class Compat {
	private Compat() {}

	/** under is drawn below the normal game screen, over is drawn on top of it. */
	public static void hud(Consumer<Draw> under, Consumer<Draw> over) {
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("streamchaos", "effects"), g -> under.accept(new Draw(g)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("streamchaos", "votes"), g -> over.accept(new Draw(g)));
	}

	public static float partialTick() { return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false); }
	public static List<AbstractWidget> widgets(Screen screen) { return Screens.getWidgets(screen); }

	public static void setScreen(Screen screen) { Minecraft.getInstance().gui.setScreen(screen); }
	public static Screen screen() { return Minecraft.getInstance().gui.screen(); }
	/** True after pressing F1. */
	public static boolean hudHidden() { return Minecraft.getInstance().gui.hud.isHidden(); }

	/** A line in the chat box. */
	public static void tell(Player player, Component text) { player.sendSystemMessage(text); }
	/** A short message above the hotbar. */
	public static void overlay(Player player, Component text) { player.sendOverlayMessage(text); }
	public static void drop(Player player, ItemStack stack) { player.drop(stack, true, Prediction.SERVER_ONLY); }
	public static void giveBack(Player player, ItemStack stack) { player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY); }
	public static SoundInstance uiSound(SoundEvent sound, float pitch) { return SimpleSoundInstance.forUI(Holder.direct(sound), pitch, 1); }
	/** Tells the game to send a push to the player. */
	public static void sendPush(Player player) { player.syncVelocity = true; }
}
