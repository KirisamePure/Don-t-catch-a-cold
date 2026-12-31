package io.github.kirisamepure.dontcatchacold.client.umbrella;

import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlock;
import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlockEntity;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.BlockOutlineRenderState;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Outlines only the umbrella or the cell that would be used by a click, instead of the whole stand. */
public final class UmbrellaStandOutline {
	private UmbrellaStandOutline() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register(UmbrellaStandOutline::replace);
	}

	private static void replace(WorldExtractionContext context, @Nullable HitResult result) {
		BlockOutlineRenderState outline = context.worldState().blockOutlineRenderState;

		if (outline == null || !(result instanceof BlockHitResult hit) || !hit.getBlockPos().equals(outline.pos())) {
			return;
		}

		BlockState state = context.world().getBlockState(hit.getBlockPos());

		if (state.getBlock() instanceof UmbrellaStandBlock && Minecraft.getInstance().player != null
			&& context.world().getBlockEntity(hit.getBlockPos()) instanceof UmbrellaStandBlockEntity stand) {
			int slot = UmbrellaStandBlock.getSlot(state, hit, stand, Minecraft.getInstance().player);
			context.worldState().blockOutlineRenderState = new BlockOutlineRenderState(
				outline.pos(), outline.isTranslucent(), outline.highContrast(),
				UmbrellaStandBlock.getSlotShape(state, stand, slot)
			);
		}
	}
}
