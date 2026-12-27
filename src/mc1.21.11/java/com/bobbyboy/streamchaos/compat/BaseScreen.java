package com.bobbyboy.streamchaos.compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A menu that draws its own text over the buttons. */
public abstract class BaseScreen extends Screen {
	protected BaseScreen(Component title) { super(title); }

	protected abstract void draw(Draw c);

	@Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		draw(new Draw(g));
	}
}
