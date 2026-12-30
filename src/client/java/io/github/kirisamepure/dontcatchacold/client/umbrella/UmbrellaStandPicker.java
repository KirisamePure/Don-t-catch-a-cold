package io.github.kirisamepure.dontcatchacold.client.umbrella;

import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The handles of the umbrellas in the back row are above the block. Vanilla only checks the shapes of the blocks that
 * the line of sight goes through, so it would miss them.
 */
public final class UmbrellaStandPicker {
	private UmbrellaStandPicker() {
	}

	/** Returns the handle that was hit, if it is closer than the given result. */
	public static HitResult pick(Level level, Vec3 from, Vec3 direction, double range, HitResult result) {
		BlockHitResult handle = BlockGetter.traverseBlocks(from, from.add(direction.scale(range)), level, (blocks, pos) -> {
			BlockPos below = pos.below();
			BlockState state = blocks.getBlockState(below);
			return state.getBlock() instanceof UmbrellaStandBlock
				? state.getShape(blocks, below, CollisionContext.empty()).clip(from, from.add(direction.scale(range)), below) : null;
		}, blocks -> null);

		if (handle == null || result.getType() != HitResult.Type.MISS
			&& result.getLocation().distanceToSqr(from) <= handle.getLocation().distanceToSqr(from)) {
			return result;
		}

		return handle;
	}
}
