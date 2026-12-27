package com.bobbyboy.streamchaos.compat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

/** The few drawing commands the mod uses, so the rest of the code is the same for every Minecraft version. */
public final class Draw {
	private final GuiGraphicsExtractor g;

	public Draw(GuiGraphicsExtractor g) { this.g = g; }

	public void fill(int x1, int y1, int x2, int y2, int color) { g.fill(x1, y1, x2, y2, color); }
	public void text(Font font, String text, int x, int y, int color, boolean shadow) { g.text(font, text, x, y, color, shadow); }
	public void text(Font font, Component text, int x, int y, int color, boolean shadow) { g.text(font, text, x, y, color, shadow); }
	public Matrix3x2fStack pose() { return g.pose(); }
	public void blur() { g.blurBeforeThisStratum(); }
}
