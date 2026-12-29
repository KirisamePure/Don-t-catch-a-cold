package io.github.kirisamepure.dontcatchacold.client.mixin;

import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaAnimations;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaArmPose;
import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("TAIL")
	)
	private void dontcatchacold$extractUmbrellaArms(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		boolean rightHanded = avatar.getMainArm() == HumanoidArm.RIGHT;
		Float mainArm = getRaised(avatar, InteractionHand.MAIN_HAND, partialTick);
		Float offArm = getRaised(avatar, InteractionHand.OFF_HAND, partialTick);
		state.setData(UmbrellaArmPose.RIGHT, rightHanded ? mainArm : offArm);
		state.setData(UmbrellaArmPose.LEFT, rightHanded ? offArm : mainArm);
	}

	@Unique
	private static Float getRaised(Avatar avatar, InteractionHand hand, float partialTick) {
		if (!(avatar.getItemInHand(hand).getItem() instanceof UmbrellaItem)) {
			return null;
		}

		// The arm is up before the umbrella is fully opened
		return Mth.clamp(UmbrellaAnimations.getOpenness(avatar, hand, partialTick) * 1.5F, 0.0F, 1.0F);
	}
}
