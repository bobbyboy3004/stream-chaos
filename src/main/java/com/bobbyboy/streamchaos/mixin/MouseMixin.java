package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.TakeControl;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game calls this once per frame, which is when chat gets to move the camera. */
@Mixin(Mouse.class)
public class MouseMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void streamchaos$chatLook(CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		TakeControl.frame(client.player, client.isPaused());
	}
}
