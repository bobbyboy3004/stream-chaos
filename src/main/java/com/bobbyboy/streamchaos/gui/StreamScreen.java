package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.*;
import com.bobbyboy.streamchaos.chat.Platform;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** Options > Stream... */
public class StreamScreen extends Screen {
	private final Screen parent;
	private final ChaosConfig config = StreamChaos.CONFIG;
	private final Engine engine = StreamChaos.ENGINE;
	private boolean chatChanged;

	public StreamScreen(Screen parent) {
		super(Text.literal("Stream Settings"));
		this.parent = parent;
	}

	private void button(int x, int y, int w, String label, String tip, Runnable action) {
		addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).tooltip(Tooltip.of(Text.literal(tip))).build());
	}

	private int rowY(int row) { return 72 + row * 22; }

	@Override protected void init() {
		int left = width / 2 - 155;
		int i = 0;
		for (Platform p : Platform.values())
			button(left + i++ * 78, 22, 76, (config.on(p) ? "[x] " : "[  ] ") + p.label, "Click if you stream on " + p.label, () -> {
				config.toggle(p);
				chatChanged = true;
				clearAndInit();
			});
		button(left, 46, 310, "Enable multiple stream: " + (config.multiStream ? "ON" : "OFF"), "Turn on to stream on more than one platform at once. All votes are added together.", () -> {
			config.setMulti(!config.multiStream);
			chatChanged = true;
			clearAndInit();
		});

		int row = 0;
		for (Platform p : Platform.values()) {
			if (!config.on(p)) continue;
			boolean tiktok = p == Platform.TIKTOK;
			TextFieldWidget field = new TextFieldWidget(textRenderer, left + 48, rowY(row), tiktok ? 84 : 130, 18, Text.literal(p.label + " username"));
			field.setMaxLength(100);
			field.setText(config.user(p));
			field.setChangedListener(text -> { config.usernames.put(p.name(), text); chatChanged = true; });
			addDrawableChild(field);
			if (tiktok)
				button(left + 135, rowY(row) - 1, 44, config.tiktokKey.isEmpty() ? "Key" : "Key OK",
						"TikTok needs a free key from eulerstream.com. Copy your key there, then click here to paste it. It is never shown on screen, so it's safe while live.", () -> {
							String key = client.keyboard.getClipboard().trim();
							if (key.isEmpty() || key.length() > 300 || key.contains(" ") || key.contains("\n")) return;
							config.tiktokKey = key;
							chatChanged = true;
							clearAndInit();
						});
			row++;
		}

		addDrawableChild(new Slider(left, 162, "Vote time", 10, 90, config.voteSeconds) {
			@Override void changed(int v) { config.voteSeconds = v; }
		});
		addDrawableChild(new Slider(left + 157, 162, "Break between votes", 5, 300, config.breakSeconds) {
			@Override void changed(int v) { config.breakSeconds = v; }
		});
		String mode = switch (config.mode) { case AUTO -> "When live"; case ALWAYS -> "Always"; case OFF -> "Off"; };
		button(left, 186, 101, "Voting: " + mode, "When live: starts by itself when your stream starts.\nAlways: starts as soon as chat connects.\nOff: never.", () -> {
			config.mode = ChaosConfig.Mode.values()[(config.mode.ordinal() + 1) % 3];
			chatChanged = true;
			clearAndInit();
		});
		button(left + 104, 186, 101, "Test mode: " + (engine.testMode ? "ON" : "OFF"), "Pretend viewers vote, so you can try it without streaming. Join a world first.", () -> {
			engine.testMode = !engine.testMode && client.world != null && Engine.allowed(client);
			clearAndInit();
		});
		button(left + 208, 186, 102, "Events...", "Turn events on or off, or try one right now", () -> client.setScreen(new EventsScreen(this)));
		button(left + 78, 210, 76, "Alerts...", "Donations and follows in the corner of your screen", () -> { StreamChaos.save(); client.setScreen(new AlertsScreen(this)); });
		button(left, 210, 76, "Stop all", "Panic button! Ends every event and clears every card.", () -> engine.stopEverything(client));
		button(left + 156, 210, 76, "Chaos...", "Sizes, super chaos and donor powers", () -> { StreamChaos.save(); client.setScreen(new ChaosScreen(this)); });
		button(left + 234, 210, 76, "Done", "Save and go back", this::close);
	}

	@Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
		super.render(c, mouseX, mouseY, delta);
		c.drawText(textRenderer, title, width / 2 - textRenderer.getWidth(title) / 2, 8, 0xFFFFFFFF, true);
		int left = width / 2 - 155, row = 0;
		for (Platform p : Platform.values()) {
			if (!config.on(p)) continue;
			c.drawText(textRenderer, p.label, left, rowY(row) + 5, p.color, true);
			String status = chatChanged && !config.user(p).isEmpty() ? "Click Done to connect" : engine.status(p);
			c.drawText(textRenderer, textRenderer.trimToWidth(status, 126), left + 184, rowY(row) + 5, engine.live(p) ? 0xFF55FF55 : 0xFFAAAAAA, true);
			row++;
		}
		if (row == 0) {
			String hint = "Pick where you stream, then enter your username";
			c.drawText(textRenderer, hint, width / 2 - textRenderer.getWidth(hint) / 2, 100, 0xFFAAAAAA, true);
		}
	}

	@Override public void close() {
		StreamChaos.save();
		if (chatChanged && client.world != null) engine.reconnect();
		chatChanged = false;
		client.setScreen(parent);
	}

	abstract static class Slider extends SliderWidget {
		private final String label;
		private final int min, max;
		private final String unit;

		Slider(int x, int y, String label, int min, int max, int now) { this(x, y, label, min, max, now, "s"); }
		Slider(int x, int y, String label, int min, int max, int now, String unit) {
			super(x, y, 153, 20, Text.literal(""), (now - min) / (double) (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.unit = unit;
			updateMessage();
		}

		abstract void changed(int v);
		private int number() { return (int) Math.round(min + value * (max - min)); }
		@Override protected void updateMessage() { setMessage(Text.literal(label + ": " + number() + unit)); }
		@Override protected void applyValue() { changed(number()); }
	}
}
