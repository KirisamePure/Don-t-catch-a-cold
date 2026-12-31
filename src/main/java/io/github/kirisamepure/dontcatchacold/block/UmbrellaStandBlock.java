package io.github.kirisamepure.dontcatchacold.block;

import java.util.Map;

import com.mojang.serialization.MapCodec;
import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Two blocks wide. Each half has its own block entity with four umbrellas: two in the front row and two in the back row.
 * Slots are numbered from the right to the left when looking at the front, the front row comes first.
 */
public class UmbrellaStandBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final MapCodec<UmbrellaStandBlock> CODEC = simpleCodec(UmbrellaStandBlock::new);
	public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
	public static final int SLOTS = 4;

	/** In pixels, for a stand that faces north. */
	private static final double ROW_BORDER = 7.5;
	private static final double HEIGHT = 24.0;
	/** Higher than the block, see UmbrellaStandPicker. */
	private static final double UMBRELLA_HEIGHT = 31.0;
	private static final double UMBRELLA_RADIUS = 3.0;

	private static final VoxelShape[] CELLS = new VoxelShape[SLOTS];
	private static final VoxelShape[] UMBRELLAS = new VoxelShape[SLOTS];
	private static final Map<Direction, VoxelShape> COLLISION_SHAPES;
	/** For every combination of umbrellas, one bit per slot. */
	private static final Map<Direction, VoxelShape>[] SHAPES;

	static {
		VoxelShape frame = Shapes.empty();

		for (int slot = 0; slot < SLOTS; slot++) {
			double x = slotX(slot) * 16.0;
			double z = slotZ(slot) * 16.0;
			CELLS[slot] = isBack(slot)
				? Block.box(x - 4.0, 0.0, ROW_BORDER, x + 4.0, HEIGHT, 16.0)
				: Block.box(x - 4.0, 0.0, 0.0, x + 4.0, HEIGHT, ROW_BORDER);
			UMBRELLAS[slot] = Block.box(
				x - UMBRELLA_RADIUS, 1.0, z - UMBRELLA_RADIUS, x + UMBRELLA_RADIUS, UMBRELLA_HEIGHT, z + UMBRELLA_RADIUS
			);
			frame = Shapes.or(frame, CELLS[slot]);
		}

		COLLISION_SHAPES = Shapes.rotateHorizontal(frame);
		@SuppressWarnings("unchecked")
		Map<Direction, VoxelShape>[] shapes = new Map[1 << SLOTS];

		for (int umbrellas = 0; umbrellas < shapes.length; umbrellas++) {
			VoxelShape shape = frame;

			for (int slot = 0; slot < SLOTS; slot++) {
				if ((umbrellas & 1 << slot) != 0) {
					shape = Shapes.or(shape, UMBRELLAS[slot]);
				}
			}

			shapes[umbrellas] = Shapes.rotateHorizontal(shape);
		}

		SHAPES = shapes;
	}

	public UmbrellaStandBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.LEFT));
	}

	@Override
	protected MapCodec<UmbrellaStandBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new UmbrellaStandBlockEntity(pos, state);
	}

	// Slots

	public static boolean isBack(int slot) {
		return slot >= 2;
	}

	/** Center of a slot in blocks, for a stand that faces north. */
	public static float slotX(int slot) {
		return slot % 2 == 0 ? 0.25F : 0.75F;
	}

	public static float slotZ(int slot) {
		return (isBack(slot) ? 11.5F : 4.0F) / 16.0F;
	}

	private static int getSlot(BlockState state, BlockHitResult hit) {
		// A bit below the surface, because the front of the back row is exactly on the border
		Vec3 inside = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos())).subtract(hit.getDirection().getUnitVec3().scale(0.01));
		double x;
		double z;

		switch (state.getValue(FACING)) {
			case EAST -> {
				x = inside.z;
				z = -inside.x;
			}
			case SOUTH -> {
				x = -inside.x;
				z = -inside.z;
			}
			case WEST -> {
				x = -inside.z;
				z = inside.x;
			}
			default -> {
				x = inside.x;
				z = inside.z;
			}
		}

		return (z + 0.5 >= ROW_BORDER / 16.0 ? 2 : 0) + (x > 0.0 ? 1 : 0);
	}

	/**
	 * The slot that a click is for. One row hides the other one, so if there is nothing to do in the targeted row,
	 * it is the slot behind: the next free cell with an umbrella in the hand, and the next umbrella without.
	 */
	public static int getSlot(BlockState state, BlockHitResult hit, UmbrellaStandBlockEntity stand, Player player) {
		int slot = getSlot(state, hit);
		int behind = slot ^ 2;
		boolean wantsEmpty = UmbrellaItem.isHeldBy(player);
		return stand.getItem(slot).isEmpty() != wantsEmpty && stand.getItem(behind).isEmpty() == wantsEmpty ? behind : slot;
	}

	/** What a click on this slot is for: the umbrella, or the empty cell. */
	public static VoxelShape getSlotShape(BlockState state, UmbrellaStandBlockEntity stand, int slot) {
		return Shapes.rotateHorizontal(stand.getItem(slot).isEmpty() ? CELLS[slot] : UMBRELLAS[slot]).get(state.getValue(FACING));
	}

	@Override
	protected InteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (!(stack.getItem() instanceof UmbrellaItem) || !(level.getBlockEntity(pos) instanceof UmbrellaStandBlockEntity stand)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		int slot = getSlot(state, hit, stand, player);

		if (!stand.getItem(slot).isEmpty()) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		if (!level.isClientSide()) {
			player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
			stand.setItem(slot, stack.consumeAndReturn(1, player));
			level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundSource.BLOCKS, 1.0F, 1.0F);
			level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof UmbrellaStandBlockEntity stand)) {
			return InteractionResult.PASS;
		}

		int slot = getSlot(state, hit, stand, player);

		if (stand.getItem(slot).isEmpty()) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			ItemStack umbrella = stand.removeItem(slot, 1);
			level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundSource.BLOCKS, 1.0F, 1.0F);
			level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);

			if (player.getMainHandItem().isEmpty()) {
				player.setItemInHand(InteractionHand.MAIN_HAND, umbrella);
			} else if (!player.getInventory().add(umbrella)) {
				player.drop(umbrella, false);
			}
		}

		return InteractionResult.SUCCESS;
	}

	// Shapes

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		int umbrellas = level.getBlockEntity(pos) instanceof UmbrellaStandBlockEntity stand ? stand.getOccupiedSlots() : 0;
		return SHAPES[umbrellas].get(state.getValue(FACING));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return COLLISION_SHAPES.get(state.getValue(FACING));
	}

	@Override
	protected VoxelShape getOcclusionShape(BlockState state) {
		return Shapes.empty();
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	// Two halves, like a bed

	private static Direction getPartnerDirection(BlockState state) {
		Direction toRight = state.getValue(FACING).getCounterClockWise();
		return state.getValue(PART) == Part.LEFT ? toRight : toRight.getOpposite();
	}

	private static boolean isPartner(BlockState state, BlockState other) {
		return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(PART) != state.getValue(PART);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());

		// To the right of the clicked place, or to the left if there is no space
		for (Part part : Part.values()) {
			BlockState half = state.setValue(PART, part);
			BlockPos partner = context.getClickedPos().relative(getPartnerDirection(half));

			if (canBePlaced(context, partner) && canBePlaced(context, context.getClickedPos())) {
				return half;
			}
		}

		return null;
	}

	/** The stand is higher than a block, so it needs some space above. */
	private static boolean canBePlaced(BlockPlaceContext context, BlockPos pos) {
		Level level = context.getLevel();
		return level.getWorldBorder().isWithinBounds(pos)
			&& level.getBlockState(pos).canBeReplaced(context) && level.getBlockState(pos.above()).canBeReplaced(context);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);

		if (!level.isClientSide()) {
			level.setBlock(pos.relative(getPartnerDirection(state)), state.cycle(PART), Block.UPDATE_ALL);
			level.updateNeighborsAt(pos, Blocks.AIR);
			state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
		}
	}

	@Override
	protected BlockState updateShape(
		BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
		Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random
	) {
		if (direction == getPartnerDirection(state) && !isPartner(state, neighbor)) {
			return Blocks.AIR.defaultBlockState();
		}

		return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
	}

	/** Only the left half drops the item. In creative mode it is removed without a drop before the right half. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(PART) == Part.RIGHT) {
			BlockPos partnerPos = pos.relative(getPartnerDirection(state));
			BlockState partner = level.getBlockState(partnerPos);

			if (isPartner(state, partner)) {
				level.setBlock(partnerPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				level.levelEvent(player, 2001, partnerPos, Block.getId(partner));
			}
		}

		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return mirror == Mirror.NONE ? state : state.rotate(mirror.getRotation(state.getValue(FACING))).cycle(PART);
	}

	/** When looking at the front. */
	public enum Part implements StringRepresentable {
		LEFT("left"),
		RIGHT("right");

		private final String name;

		Part(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return this.name;
		}
	}
}
