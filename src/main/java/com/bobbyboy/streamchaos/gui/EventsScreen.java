package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.*;
import com.bobbyboy.streamchaos.events.ChaosEvent;
import com.bobbyboy.streamchaos.events.Events;
import com.bobbyboy.streamchaos.compat.Draw;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import com.bobbyboy.streamchaos.compat.BaseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Turn events on or off, or set one off right away to see what it does. */
public class EventsScreen extends BaseScreen {
	private static final int PER_PAGE = 14;
	private final Screen parent;
	private int page;
	private static int hell;

	public EventsScreen(Screen parent) {
		super(Component.literal("Events"));
		this.parent = parent;
	}

	private Button button(int x, int y, int w, String label, String tip, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal(tip))).build());
	}

	@Override protected void init() {
		int left = width / 2 - 155, pages = (Events.ALL.size() + PER_PAGE - 1) / PER_PAGE;
		for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < Events.ALL.size(); i++) {
			ChaosEvent e = Events.ALL.get(page * PER_PAGE + i);
			int x = left + (i % 2) * 157, y = 24 + (i / 2) * 23;
			boolean on = !StreamChaos.CONFIG.disabledEvents.contains(e.id);
			button(x, y, 117, (on ? "[x] " : "[  ] ") + e.name, e.blurb + (StreamChaos.CONFIG.lessFlashing && e.flashy() ? "\nOff, because Less flashing is on" : ""), () -> {
				if (on) StreamChaos.CONFIG.disabledEvents.add(e.id); else StreamChaos.CONFIG.disabledEvents.remove(e.id);
				rebuildWidgets();
			});
			Button go = button(x + 119, y, 34, hell == 0 ? "Try" : "Hell", "Make this happen right now", () -> {
				StreamChaos.save();
				StreamChaos.ENGINE.trigger(minecraft, e, hell);
				Compat.setScreen(null);
			});
			go.active = !(StreamChaos.CONFIG.lessFlashing && e.flashy()) && minecraft.level != null && Engine.allowed(minecraft) && (e.client || minecraft.getSingleplayerServer() != null);
		}
		button(left, 190, 80, "< Back", "Previous page", () -> { page = Math.max(0, page - 1); rebuildWidgets(); }).active = page > 0;
		button(width / 2 - 72, 213, 144, new String[] {"Difficulty: Normal", "Difficulty: Super Chaos", "Difficulty: Donate Chaos"}[hell], "How hard the event is when you press the button next to it", () -> { hell = (hell + 1) % 3; rebuildWidgets(); });
		button(width / 2 - 72, 190, 144, "Done", "Save and go back", this::onClose);
		button(left + 230, 190, 80, "Next >", "Next page", () -> { page = Math.min(pages - 1, page + 1); rebuildWidgets(); }).active = page < pages - 1;
	}

	@Override protected void draw(Draw c) {
		c.text(font, title, width / 2 - font.width(title) / 2, 8, 0xFFFFFFFF, true);
	}

	@Override public void onClose() {
		StreamChaos.save();
		Compat.setScreen(parent);
	}
}
