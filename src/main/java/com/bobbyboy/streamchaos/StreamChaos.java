package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.gui.Hud;
import com.bobbyboy.streamchaos.gui.StreamScreen;
import java.nio.file.Path;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class StreamChaos implements ClientModInitializer {
	private static final String[] NOISES = {"entity.creeper.primed", "entity.ghast.scream", "entity.enderman.stare", "entity.warden.nearby_closest",
			"entity.tnt.primed", "block.chest.open", "entity.zombie.ambient", "ambient.cave"};

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("streamchaos.json");
	public static final ChaosConfig CONFIG = ChaosConfig.load(FILE);
	public static final Engine ENGINE = new Engine(CONFIG);
	private static final Random RANDOM = new Random();
	private static boolean boo;

	public static void save() { CONFIG.save(FILE); }

	@Override public void onInitializeClient() {
		ServerSide.register();
		HudElementRegistry.addFirst(Identifier.of("streamchaos", "effects"), (context, counter) -> { Hud.partial = counter.getTickProgress(false); Hud.effects(context); });
		HudElementRegistry.addLast(Identifier.of("streamchaos", "votes"), (context, counter) -> { Hud.timers(context); Hud.panel(context); Hud.result(context); Hud.control(context); Hud.donorChaos(context); Hud.alerts(context); Hud.superIntro(context); Hud.secrets(context); Hud.warning(context); });
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			ENGINE.tick(client);
			Hud.tick();
			if (client.player != null && !client.isPaused()) control(client, client.player);
		});
		ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> Secrets.mined(MinecraftClient.getInstance()));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof OptionsScreen)
				Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Stream..."), b -> client.setScreen(new StreamScreen(screen)))
						.dimensions(width - 86, 6, 80, 20).build());
		});
	}

	private static void control(MinecraftClient client, ClientPlayerEntity player) {
		if (ClientFx.jumping && player.isOnGround()) {
			player.jump();
			if (ClientFx.level > 0) player.addVelocity(0, 0.25 * ClientFx.level, 0);
		}
		if (ClientFx.hotbar && RANDOM.nextInt(24 / (1 + ClientFx.level)) == 0) player.getInventory().setSelectedSlot(RANDOM.nextInt(9));
		if (ClientFx.boo && !boo) { Engine.sound(client, "entity.ghast.scream", 0.7f); Engine.sound(client, "entity.enderman.stare", 0.8f); }
		boo = ClientFx.boo;
		if (ClientFx.countdown > 0 && --ClientFx.countdown % 20 == 0 && ClientFx.countdown > 60) Engine.sound(client, "block.note_block.pling", 0.6f);
		if (ClientFx.ice && player.isSprinting() && player.isOnGround() && RANDOM.nextInt(14 / (1 + ClientFx.level)) == 0) {
			double angle = Math.toRadians(player.getYaw()) + (RANDOM.nextBoolean() ? 0 : Math.PI);
			player.addVelocity(Math.cos(angle) * 0.4, 0.08, Math.sin(angle) * 0.4);
		}
		if (ClientFx.noises && RANDOM.nextInt(70 / (1 + ClientFx.level * 3)) == 0) Engine.sound(client, NOISES[RANDOM.nextInt(NOISES.length)], 1);
	}
}
