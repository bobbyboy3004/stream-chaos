package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.events.Tsunami;
import net.minecraft.block.BlockState;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tsunami water never flows by itself, so it can't spill and flood the world. All other water works as usual. */
@Mixin(FlowableFluid.class)
public class CalmWaterMixin {
	@Inject(method = "onScheduledTick", at = @At("HEAD"), cancellable = true)
	private void streamchaos$noSpill(ServerWorld world, BlockPos pos, BlockState block, FluidState fluid, CallbackInfo ci) {
		if (Tsunami.owns(world, pos)) ci.cancel();
	}
}
