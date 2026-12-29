package io.github.kirisamepure.dontcatchacold.client.mixin;

import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaArmPose;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	@Shadow @Final public ModelPart rightArm;
	@Shadow @Final public ModelPart leftArm;

	/** After the poses of all other items, but before the arm swing is added. */
	@Inject(
		method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/model/HumanoidModel;setupAttackAnimation(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;F)V"
		)
	)
	private void dontcatchacold$raiseUmbrellaArms(HumanoidRenderState state, CallbackInfo ci) {
		Float right = state.getData(UmbrellaArmPose.RIGHT);
		Float left = state.getData(UmbrellaArmPose.LEFT);

		if (right != null) {
			UmbrellaArmPose.apply(this.rightArm, right, true, state.isCrouching);
		}

		if (left != null) {
			UmbrellaArmPose.apply(this.leftArm, left, false, state.isCrouching);
		}
	}
}
