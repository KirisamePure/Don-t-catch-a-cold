package io.github.kirisamepure.dontcatchacold.client.mixin.iris;

import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;

/**
 * With a shader pack, Iris only draws translucent blocks in the translucent hand pass. Everything else has no blending,
 * so the transparent umbrella and the water drops of all umbrellas would be opaque in first person.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
abstract class HandRendererMixin {
	@Inject(method = "isHandTranslucent", at = @At("HEAD"), cancellable = true, remap = false)
	private void dontcatchacold$translucentUmbrella(InteractionHand hand, CallbackInfoReturnable<Boolean> cir) {
		if (Minecraft.getInstance().player.getItemInHand(hand).getItem() instanceof UmbrellaItem) {
			cir.setReturnValue(true);
		}
	}
}
