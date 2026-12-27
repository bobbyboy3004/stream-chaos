package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.ClientFx;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes "I Need Glasses" much blurrier, whatever the menu blur setting is. The saved setting isn't changed. */
@Mixin(Options.class)
public class StrongBlurMixin {
	@Inject(method = "getMenuBackgroundBlurriness", at = @At("RETURN"), cancellable = true)
	private void streamchaos$glasses(CallbackInfoReturnable<Integer> cir) {
		if (ClientFx.blurry) cir.setReturnValue(16 + ClientFx.level * 8);
	}
}
