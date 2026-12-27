package com.bobbyboy.streamchaos.gui;

import com.bobbyboy.streamchaos.StreamChaos;
import com.bobbyboy.streamchaos.compat.BaseScreen;
import com.bobbyboy.streamchaos.compat.Compat;
import com.bobbyboy.streamchaos.compat.Draw;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Flashing lights warning. The whole mod stays off until someone agrees to it. */
public class WarningScreen extends BaseScreen {
	private static final int READ = 60; // the agree buttons wait 3 seconds, so nobody clicks past it by accident
	private static final String[] LINES = {
		"Stream Chaos has flashing and glitching effects.",
		"They can cause seizures, even in people who never had one.",
		"Do NOT use it if you have photosensitive epilepsy.",
		"",
		"Dizzy, twitching, or seeing strangely? STOP PLAYING.",
		"Press Esc, look away, and tell someone near you.",
		"",
		"Viewers see it too. Put a warning in your stream title."};
	private final Screen parent, next;
	private Button calm, all;
	private int age;

	/** next opens after agreeing, parent after saying no. */
	public WarningScreen(Screen parent, Screen next) {
		super(Component.literal("Flashing Lights Warning"));
		this.parent = parent;
		this.next = next;
	}

	private Button button(int y, String label, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(width / 2 - 120, y, 240, 20).build());
	}

	@Override protected void init() {
		calm = button(146, "I agree: less flashing (safer)", () -> agree(true));
		all = button(170, "I agree: all effects", () -> agree(false));
		button(200, "No, keep the mod off", this::onClose);
		calm.active = all.active = age >= READ;
	}

	private void agree(boolean less) {
		StreamChaos.CONFIG.agreed = true;
		StreamChaos.CONFIG.lessFlashing = less;
		StreamChaos.save();
		Compat.setScreen(next);
	}

	@Override public void tick() {
		if (++age == READ) calm.active = all.active = true;
	}

	@Override protected void draw(Draw c) {
		Hud.big(c, font, "FLASHING LIGHTS", width / 2 - font.width("FLASHING LIGHTS"), 14, 2, 0xFFFFD42A, true);
		for (int i = 0; i < LINES.length; i++)
			c.text(font, LINES[i], width / 2 - font.width(LINES[i]) / 2, 42 + i * 12, i == 2 || i == 4 ? 0xFFFFD42A : 0xFFFFFFFF, true);
	}

	@Override public void onClose() { Compat.setScreen(parent); }
}
