package com.bobbyboy.streamchaos.compat;

import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** Everything else that is different between Minecraft versions. */
public final class Compat {
	private Compat() {}

	/** under is drawn below the normal game screen, over is drawn on top of it. */
	public static void hud(Consumer<Draw> under, Consumer<Draw> over) {
		HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("streamchaos", "effects"), (g, tick) -> under.accept(new Draw(g)));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("streamchaos", "votes"), (g, tick) -> over.accept(new Draw(g)));
	}

	public static float partialTick() { return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false); }
	public static List<AbstractWidget> widgets(Screen screen) { return Screens.getButtons(screen); }
}
