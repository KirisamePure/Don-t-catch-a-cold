package io.github.kirisamepure.dontcatchacold.client.mixin;

import io.github.kirisamepure.dontcatchacold.client.rain.LensRain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** After the world and the hand, but before the GUI. */
	@Inject(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V",
			shift = At.Shift.AFTER
		)
	)
	private void dontcatchacold$renderLensRain(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
		LensRain.render(deltaTracker);
	}
}
