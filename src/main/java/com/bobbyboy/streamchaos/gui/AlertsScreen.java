package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.*;
import com.bobbyboy.streamchaos.chat.Alert;
import com.bobbyboy.streamchaos.chat.Platform;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Donation and follow cards. */
public class AlertsScreen extends Screen {
	private final Screen parent;
	private final ChaosConfig config = StreamChaos.CONFIG;
	private int test;

	public AlertsScreen(Screen parent) {
		super(Text.literal("Donations and Follows"));
		this.parent = parent;
	}

	private void button(int x, int y, int w, String label, String tip, Runnable action) {
		addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).tooltip(Tooltip.of(Text.literal(tip))).build());
	}

	@Override protected void init() {
		int left = width / 2 - 155;
		button(left, 24, 153, "Donations: " + (config.donations ? "ON" : "OFF"), "Shows who donated, how much, and their message. Bigger donations stay longer.", () -> { config.donations = !config.donations; clearAndInit(); });
		button(left + 157, 24, 153, "Follows: " + (config.follows ? "ON" : "OFF"), "Shows who just followed you", () -> { config.follows = !config.follows; clearAndInit(); });
		button(left, 48, 310, "Corner: " + config.corner.label, "Where the cards appear. The vote panel is on the right side.", () -> {
			config.corner = ChaosConfig.Corner.values()[(config.corner.ordinal() + 1) % ChaosConfig.Corner.values().length];
			clearAndInit();
		});
		button(left, 72, 206, config.streamlabsKey.isEmpty() ? "Paste Streamlabs key" : "Streamlabs key saved (paste a new one)",
				"On streamlabs.com go to Settings > API Settings > API Tokens and copy \"Your Socket API Token\", then click here. It is never shown on screen, so it's safe while live.", () -> {
					String key = client.keyboard.getClipboard().trim();
					if (key.length() < 20 || key.length() > 2000 || key.contains(" ") || key.contains("\n")) return;
					config.streamlabsKey = key;
					apply();
				});
		button(left + 210, 72, 100, "Remove key", "Forget the Streamlabs key", () -> { config.streamlabsKey = ""; apply(); });
		button(left, 162, 101, "Test donation", "Shows a pretend donation: $1, $10, $20, $100, then $500. The last two set off real events!", () -> {
			String[][] fake = {{"$1.00", "love the stream!"}, {"$10.00", "Can you say hi to my dog? His name is Biscuit"}, {"$20.00", "This mod is so funny, please vote for the tsunami again chat"}, {"$100.00", "BIGGEST FAN! I want to pick an event!"}, {"$500.00", "I am in charge now. Good luck!"}};
			String[] f = fake[test++ % fake.length];
			Alerts.add(new Alert(Alert.Kind.DONATION, "Test", 0xFFFFC94D, "TestViewer" + ThreadLocalRandom.current().nextInt(100), "donated " + f[0], Alert.toUsd(f[0]), f[1]));
		});
		button(left + 104, 162, 101, "Test follow", "Shows a pretend follow", () -> Alerts.add(Alert.follow(Platform.values()[test++ % 4], "NewFan" + ThreadLocalRandom.current().nextInt(100))));
		button(left + 208, 162, 102, "Clear cards", "Takes every card off your screen", Alerts::clear);
		button(width / 2 - 77, 210, 153, "Done", "Save and go back", this::close);
	}

	private void apply() {
		StreamChaos.save();
		if (client.world != null) StreamChaos.ENGINE.reconnect();
		clearAndInit();
	}

	private void line(DrawContext c, int y, String text, int color) { c.drawText(textRenderer, text, width / 2 - textRenderer.getWidth(text) / 2, y, color, true); }

	@Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
		super.render(c, mouseX, mouseY, delta);
		line(c, 8, title.getString(), 0xFFFFFFFF);
		String status = config.streamlabsKey.isEmpty() ? "not set up" : StreamChaos.ENGINE.streamlabsStatus();
		line(c, 98, "Streamlabs: " + status, status.equals("Connected!") ? 0xFF55FF55 : 0xFFAAAAAA);
		line(c, 114, "Works by itself: bits, subs, Super Chats, TikTok gifts", 0xFFFFFFFF);
		line(c, 126, "Needs the key: tips, Twitch follows, YouTube subs", 0xFFFFFFFF);
		line(c, 142, "$10 = middle   $100 = pick   $500 = Donate Chaos", 0xFFFFC94D);
		if (client.world == null) line(c, 190, "Join a world to see the test cards", 0xFFAAAAAA);
	}

	@Override public void close() {
		StreamChaos.save();
		client.setScreen(parent);
	}
}
