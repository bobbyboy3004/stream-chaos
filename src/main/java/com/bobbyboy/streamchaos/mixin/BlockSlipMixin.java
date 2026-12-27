package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.ClientFx;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes every floor as slippery as ice while the ice event runs. */
@Mixin(Block.class)
public class BlockSlipMixin {
	@Inject(method = "getFriction", at = @At("RETURN"), cancellable = true)
	private void streamchaos$ice(CallbackInfoReturnable<Float> cir) {
		if (ClientFx.ice && cir.getReturnValueF() < 0.985f) cir.setReturnValue(0.985f);
	}
}
