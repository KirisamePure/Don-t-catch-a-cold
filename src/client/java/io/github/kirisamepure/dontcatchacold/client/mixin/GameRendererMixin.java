package io.github.kirisamepure.dontcatchacold.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.kirisamepure.dontcatchacold.client.rain.EyeWater;
import io.github.kirisamepure.dontcatchacold.client.rain.LensRain;
import io.github.kirisamepure.dontcatchacold.client.umbrella.RainbowName;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaStandPicker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void dontcatchacold$beforeFrame(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
		RainbowName.nextFrame();
		EyeWater.turnPlayer(deltaTracker);
	}

	@ModifyExpressionValue(
		method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;pick(DFZ)Lnet/minecraft/world/phys/HitResult;")
	)
	private HitResult dontcatchacold$pickUmbrellaHandles(HitResult result, Entity entity, double blockRange, double entityRange, float partialTick) {
		return UmbrellaStandPicker.pick(
			entity.level(), entity.getEyePosition(partialTick), entity.getViewVector(partialTick), Math.max(blockRange, entityRange), result
		);
	}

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
		EyeWater.render(deltaTracker);
	}
}
