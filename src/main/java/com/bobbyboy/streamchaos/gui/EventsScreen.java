package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.*;
import com.bobbyboy.streamchaos.events.ChaosEvent;
import com.bobbyboy.streamchaos.events.Events;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Turn events on or off, or set one off right away to see what it does. */
public class EventsScreen extends Screen {
	private static final int PER_PAGE = 14;
	private final Screen parent;
	private int page;
	private static int hell;

	public EventsScreen(Screen parent) {
		super(Text.literal("Events"));
		this.parent = parent;
	}

	private ButtonWidget button(int x, int y, int w, String label, String tip, Runnable action) {
		return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run()).dimensions(x, y, w, 20).tooltip(Tooltip.of(Text.literal(tip))).build());
	}

	@Override protected void init() {
		int left = width / 2 - 155, pages = (Events.ALL.size() + PER_PAGE - 1) / PER_PAGE;
		for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < Events.ALL.size(); i++) {
			ChaosEvent e = Events.ALL.get(page * PER_PAGE + i);
			int x = left + (i % 2) * 157, y = 24 + (i / 2) * 23;
			boolean on = !StreamChaos.CONFIG.disabledEvents.contains(e.id);
			button(x, y, 117, (on ? "[x] " : "[  ] ") + e.name, e.blurb, () -> {
				if (on) StreamChaos.CONFIG.disabledEvents.add(e.id); else StreamChaos.CONFIG.disabledEvents.remove(e.id);
				clearAndInit();
			});
			ButtonWidget go = button(x + 119, y, 34, hell == 0 ? "Try" : "Hell", "Make this happen right now", () -> {
				StreamChaos.save();
				StreamChaos.ENGINE.trigger(client, e, hell);
				client.setScreen(null);
			});
			go.active = client.world != null && Engine.allowed(client) && (e.client || client.getServer() != null);
		}
		button(left, 190, 80, "< Back", "Previous page", () -> { page = Math.max(0, page - 1); clearAndInit(); }).active = page > 0;
		button(width / 2 - 72, 213, 144, new String[] {"Difficulty: Normal", "Difficulty: Super Chaos", "Difficulty: Donate Chaos"}[hell], "How hard the event is when you press the button next to it", () -> { hell = (hell + 1) % 3; clearAndInit(); });
		button(width / 2 - 72, 190, 144, "Done", "Save and go back", this::close);
		button(left + 230, 190, 80, "Next >", "Next page", () -> { page = Math.min(pages - 1, page + 1); clearAndInit(); }).active = page < pages - 1;
	}

	@Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
		super.render(c, mouseX, mouseY, delta);
		c.drawText(textRenderer, title, width / 2 - textRenderer.getWidth(title) / 2, 8, 0xFFFFFFFF, true);
	}

	@Override public void close() {
		StreamChaos.save();
		client.setScreen(parent);
	}
}
