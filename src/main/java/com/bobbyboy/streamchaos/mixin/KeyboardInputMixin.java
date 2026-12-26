package com.bobbyboy.streamchaos.mixin;

import com.bobbyboy.streamchaos.TakeControl;
import com.bobbyboy.streamchaos.TakeControl.Move;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While chat is in charge, WASD and Space come from chat instead of the keyboard. Sneak stays yours. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void streamchaos$chatKeys(CallbackInfo ci) {
		if (!TakeControl.inCharge()) return;
		boolean w = TakeControl.pressed(Move.FORWARD), a = TakeControl.pressed(Move.LEFT);
		boolean s = TakeControl.pressed(Move.BACK), d = TakeControl.pressed(Move.RIGHT);
		playerInput = new PlayerInput(w, s, a, d, TakeControl.pressed(Move.JUMP), playerInput.sneak(), false);
		movementVector = new Vec2f((a ? 1 : 0) - (d ? 1 : 0), (w ? 1 : 0) - (s ? 1 : 0)).normalize();
	}
}
