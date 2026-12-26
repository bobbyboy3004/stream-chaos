package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.ClientFx;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Slows down or flips the camera without ever touching the saved sensitivity setting. */
@Mixin(Entity.class)
public class EntityLookMixin {
	@ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double streamchaos$lookX(double value) {
		return (Object) this == MinecraftClient.getInstance().player ? value * ClientFx.lookScale() : value;
	}

	@ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private double streamchaos$lookY(double value) {
		return (Object) this == MinecraftClient.getInstance().player ? value * ClientFx.lookScale() : value;
	}
}
