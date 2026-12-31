package io.github.kirisamepure.dontcatchacold.client.umbrella;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlock;
import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlockEntity;
import org.jetbrains.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Draws the closed umbrellas, upside down with the handles on the top. The stand itself is a normal block model. */
public final class UmbrellaStandRenderer implements BlockEntityRenderer<UmbrellaStandBlockEntity, UmbrellaStandRenderer.State> {
	private static final float BOTTOM = 1.0F / 16.0F;
	/** Top of the knob, which is at the bottom here. */
	private static final float UMBRELLA_TOP = UmbrellaRenderer.TOP + 0.09F;
	/** Small umbrellas in the front row, long ones in the back row. A bit thicker than usual to look less fragile. */
	private static final float FRONT_LENGTH = 0.625F;
	private static final float FRONT_WIDTH = 1.25F;
	private static final float BACK_LENGTH = 1.1F;
	private static final float BACK_WIDTH = 1.7F;

	private final ItemModelResolver itemModelResolver;

	public UmbrellaStandRenderer(BlockEntityRendererProvider.Context context) {
		this.itemModelResolver = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(
		UmbrellaStandBlockEntity stand, State state, float partialTick, Vec3 cameraPosition, @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling
	) {
		BlockEntityRenderer.super.extractRenderState(stand, state, partialTick, cameraPosition, crumbling);
		state.facing = stand.getBlockState().getValue(UmbrellaStandBlock.FACING);

		for (int slot = 0; slot < state.umbrellas.length; slot++) {
			this.itemModelResolver.updateForTopItem(
				state.umbrellas[slot], stand.getItem(slot), ItemDisplayContext.NONE, stand.getLevel(), null, slot
			);
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.translate(0.5F, 0.0F, 0.5F);
		poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.facing.toYRot()));
		poseStack.translate(-0.5F, 0.0F, -0.5F);

		for (int slot = 0; slot < state.umbrellas.length; slot++) {
			if (state.umbrellas[slot].isEmpty()) {
				continue;
			}

			float length = UmbrellaStandBlock.isBack(slot) ? BACK_LENGTH : FRONT_LENGTH;
			float width = UmbrellaStandBlock.isBack(slot) ? BACK_WIDTH : FRONT_WIDTH;
			poseStack.pushPose();
			poseStack.translate(UmbrellaStandBlock.slotX(slot), BOTTOM + UMBRELLA_TOP * length, UmbrellaStandBlock.slotZ(slot));
			poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
			poseStack.scale(width, length, width);
			state.umbrellas[slot].submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}

		poseStack.popPose();
	}

	public static final class State extends BlockEntityRenderState {
		private final ItemStackRenderState[] umbrellas = new ItemStackRenderState[UmbrellaStandBlock.SLOTS];
		private Direction facing = Direction.NORTH;

		private State() {
			for (int slot = 0; slot < this.umbrellas.length; slot++) {
				this.umbrellas[slot] = new ItemStackRenderState();
			}
		}
	}
}
