package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.TakeControl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game calls this once per frame, which is when chat gets to move the camera. */
@Mixin(MouseHandler.class)
public class MouseMixin {
	@Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
	private void streamchaos$chatLook(CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		TakeControl.frame(client.player, client.isPaused());
	}
}
