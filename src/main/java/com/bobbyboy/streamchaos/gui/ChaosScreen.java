package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** How big everything is, super chaos, and what big donations can do. */
public class ChaosScreen extends Screen {
	private final Screen parent;
	private final ChaosConfig config = StreamChaos.CONFIG;

	public ChaosScreen(Screen parent) {
		super(Text.literal("Size and Chaos"));
		this.parent = parent;
	}

	private ButtonWidget button(int x, int y, int w, String label, String tip, Runnable action) {
		return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).tooltip(Tooltip.of(Text.literal(tip))).build());
	}

	@Override protected void init() {
		int left = width / 2 - 155;
		addDrawableChild(new StreamScreen.Slider(left, 34, "Scoreboard", 30, 150, config.boardSize, "%") { @Override void changed(int v) { config.boardSize = v; } });
		addDrawableChild(new StreamScreen.Slider(left + 157, 34, "Notifications", 30, 150, config.cardSize, "%") { @Override void changed(int v) { config.cardSize = v; } });
		addDrawableChild(new StreamScreen.Slider(left, 58, "Most at once", 1, 8, config.maxCards, "") { @Override void changed(int v) { config.maxCards = v; } });
		button(left + 157, 58, 153, "Corner: " + config.corner.label, "Where notifications appear", () -> {
			config.corner = ChaosConfig.Corner.values()[(config.corner.ordinal() + 1) % ChaosConfig.Corner.values().length];
			clearAndInit();
		});
		button(left, 82, 153, "Scoreboard back: " + (config.clearBoard ? "Clear" : "Solid"), "Clear makes the background of the scoreboard see-through", () -> { config.clearBoard = !config.clearBoard; clearAndInit(); });
		button(left + 157, 82, 153, "Effect timers: " + (config.timers ? "ON" : "OFF"), "Shows how long each effect has left", () -> { config.timers = !config.timers; clearAndInit(); });
		addDrawableChild(new StreamScreen.Slider(left, 118, "Super chaos", 0, 100, config.superChance, "% chance") { @Override void changed(int v) { config.superChance = v; } });
		button(left + 157, 118, 153, "Start super chaos now", "5 rounds where every event is much worse", () -> {
			StreamChaos.save();
			StreamChaos.ENGINE.startSuper();
			client.setScreen(null);
		}).active = client.world != null && Engine.allowed(client);
		button(left, 154, 310, "Donor powers: " + (config.donorEvents ? "ON" : "OFF"), "$10 shows in the middle first. $100 lets someone pick an event. $500 puts them in charge for 2 minutes.", () -> { config.donorEvents = !config.donorEvents; clearAndInit(); });
		addDrawableChild(new StreamScreen.Slider(left, 189, "Secrets", 0, 100, config.secretChance, "% a minute") { @Override void changed(int v) { config.secretChance = v; } });
		button(left + 157, 189, 153, "Try a secret event", "You get an order. Obey it, or everything turns red until you mine 100 blocks.", () -> {
			StreamChaos.save();
			client.setScreen(null);
			Secrets.tryOne(client);
		}).active = client.world != null && Engine.allowed(client);
		button(width / 2 - 77, 213, 153, "Done", "Save and go back", this::close);
	}

	private void line(DrawContext c, int y, String text, int color) { c.drawText(textRenderer, text, width / 2 - textRenderer.getWidth(text) / 2, y, color, true); }

	@Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
		super.render(c, mouseX, mouseY, delta);
		line(c, 8, title.getString(), 0xFFFFFFFF);
		line(c, 22, "On your screen", 0xFF4DA6FF);
		line(c, 107, "Super chaos", 0xFFFF5C5C);
		line(c, 143, "Big donations", 0xFFFFC94D);
		line(c, 178, "Secret events", 0xFFFF1028);
	}

	@Override public void close() {
		StreamChaos.save();
		client.setScreen(parent);
	}
}
