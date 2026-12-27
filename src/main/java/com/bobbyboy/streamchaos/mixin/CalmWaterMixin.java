package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.events.Tsunami;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tsunami water never flows by itself, so it can't spill and flood the world. All other water works as usual. */
@Mixin(FlowingFluid.class)
public class CalmWaterMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void streamchaos$noSpill(ServerLevel world, BlockPos pos, BlockState block, FluidState fluid, CallbackInfo ci) {
		if (Tsunami.owns(world, pos)) ci.cancel();
	}
}
