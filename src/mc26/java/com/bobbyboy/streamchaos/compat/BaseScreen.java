package com.bobbyboy.streamchaos.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A menu that draws its own text over the buttons. */
public abstract class BaseScreen extends Screen {
	protected BaseScreen(Component title) { super(title); }

	protected abstract void draw(Draw c);

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		draw(new Draw(g));
	}
}
