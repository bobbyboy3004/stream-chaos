package com.bobbyboy.streamchaos;

import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.gui.Hud;
import com.bobbyboy.streamchaos.gui.StreamScreen;
import com.bobbyboy.streamchaos.gui.WarningScreen;
import java.nio.file.Path;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public class StreamChaos implements ClientModInitializer {
	private static final String[] NOISES = {"entity.creeper.primed", "entity.ghast.scream", "entity.enderman.stare", "entity.warden.nearby_closest",
			"entity.tnt.primed", "block.chest.open", "entity.zombie.ambient", "ambient.cave"};

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("streamchaos.json");
	public static final ChaosConfig CONFIG = ChaosConfig.load(FILE);
	public static final Engine ENGINE = new Engine(CONFIG);
	private static final Random RANDOM = new Random();
	private static boolean boo, asked;
	private static int titleTicks;

	public static void save() { CONFIG.save(FILE); }

	@Override public void onInitializeClient() {
		ServerSide.register();
		Compat.hud(c -> { Hud.partial = Compat.partialTick(); Hud.effects(c); }, c -> {
			Hud.timers(c);
			Hud.panel(c);
			Hud.result(c);
			Hud.control(c);
			Hud.donorChaos(c);
			Hud.alerts(c);
			Hud.superIntro(c);
			Hud.secrets(c);
			Hud.warning(c);
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// The first thing anyone sees: the flashing lights warning
			if (!CONFIG.agreed && !asked && Compat.screen() instanceof TitleScreen title && ++titleTicks > 20) {
				asked = true;
				Compat.setScreen(new WarningScreen(title, title));
			}
			ENGINE.tick(client);
			Hud.tick();
			if (client.player != null && !client.isPaused()) control(client, client.player);
		});
		ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> Secrets.mined(Minecraft.getInstance()));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof OptionsScreen)
				Compat.widgets(screen).add(Button.builder(Component.literal("Stream..."), b -> Compat.setScreen(CONFIG.agreed ? new StreamScreen(screen) : new WarningScreen(screen, new StreamScreen(screen))))
						.bounds(width - 86, 6, 80, 20).build());
		});
	}

	private static void control(Minecraft client, LocalPlayer player) {
		if (ClientFx.jumping && player.onGround()) {
			player.jumpFromGround();
			if (ClientFx.level > 0) player.push(0, 0.25 * ClientFx.level, 0);
		}
		if (ClientFx.hotbar && RANDOM.nextInt(24 / (1 + ClientFx.level)) == 0) player.getInventory().setSelectedSlot(RANDOM.nextInt(9));
		if (ClientFx.boo && !boo) { Engine.sound(client, "entity.ghast.scream", 0.7f); Engine.sound(client, "entity.enderman.stare", 0.8f); }
		boo = ClientFx.boo;
		if (ClientFx.countdown > 0 && --ClientFx.countdown % 20 == 0 && ClientFx.countdown > 60) Engine.sound(client, "block.note_block.pling", 0.6f);
		if (ClientFx.ice && player.isSprinting() && player.onGround() && RANDOM.nextInt(14 / (1 + ClientFx.level)) == 0) {
			double angle = Math.toRadians(player.getYRot()) + (RANDOM.nextBoolean() ? 0 : Math.PI);
			player.push(Math.cos(angle) * 0.4, 0.08, Math.sin(angle) * 0.4);
		}
		if (ClientFx.noises && RANDOM.nextInt(70 / (1 + ClientFx.level * 3)) == 0) Engine.sound(client, NOISES[RANDOM.nextInt(NOISES.length)], 1);
	}
}
