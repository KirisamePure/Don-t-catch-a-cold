package io.github.kirisamepure.dontcatchacold.test;

import io.github.kirisamepure.dontcatchacold.block.ModBlocks;
import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlock;
import io.github.kirisamepure.dontcatchacold.block.UmbrellaStandBlockEntity;
import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Places an umbrella stand in every direction, and fills and empties it with real clicks. */
@SuppressWarnings("UnstableApiUsage")
public class UmbrellaStandClientTest implements FabricClientGameTest {
	private static final String[] UMBRELLAS = {"red", "light_blue", "yellow", "transparent", "rainbow", "black", "lime", "white"};

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientWorld().waitForChunksRender();
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			BlockPos origin = context.computeOnClient(client -> client.player.blockPosition());

			for (Direction facing : Direction.Plane.HORIZONTAL) {
				testStand(context, server, origin.relative(facing, 4), facing);
			}
		}
	}

	private static void testStand(ClientGameTestContext context, TestServerContext server, BlockPos left, Direction facing) {
		BlockPos right = left.relative(facing.getCounterClockWise());
		Vec3 front = Vec3.atBottomCenterOf(left).add(Vec3.atBottomCenterOf(right)).scale(0.5).add(facing.getUnitVec3().scale(2.2));
		server.runCommand("tp @a %f %f %f".formatted(front.x, front.y, front.z));
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with dontcatchacold:umbrella_stand");
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(5);
		if (facing == Direction.NORTH) {
			context.takeScreenshot("20_stand_item");
		}
		// The upper side of the ground, where the left half should be
		click(context, Vec3.atBottomCenterOf(left));
		checkHalf(context, left, facing, UmbrellaStandBlock.Part.LEFT);
		checkHalf(context, right, facing, UmbrellaStandBlock.Part.RIGHT);

		// Always clicks on the front. The second umbrella goes behind the first one
		int next = 0;

		for (int slot : new int[] {1, 0, 3, 2}) {
			for (BlockPos half : new BlockPos[] {left, right}) {
				String item = "dontcatchacold:" + UMBRELLAS[next++] + "_umbrella";
				server.runCommand("item replace entity @a hotbar.0 with " + item);
				context.waitTicks(2);
				click(context, slotPosition(half, facing, slot % 2, 0.9));
				String found = context.computeOnClient(client -> getStand(client.level.getBlockEntity(half)).getItem(slot).getItem().toString());
				check(found.equals(item), "Expected " + item + " in slot " + slot + " (" + facing + "), found " + found);
				check(context.computeOnClient(client -> client.player.getMainHandItem().isEmpty()), "The umbrella is still in the hand");
			}
		}

		// The outline should be around the handle in the center
		context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, slotPosition(left, facing, 0, 1.88)));
		context.waitTicks(3);
		context.takeScreenshot("21_stand_" + facing.getName());

		if (facing == Direction.NORTH) {
			Vec3 side = front.add(facing.getUnitVec3().scale(0.8)).add(facing.getClockWise().getUnitVec3().scale(1.5));
			server.runCommand("tp @a %f %f %f".formatted(side.x, side.y, side.z));
			context.waitTicks(5);
			context.runOnClient(client -> {
				client.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(right));
				client.options.hideGui = true;
			});
			context.waitTicks(3);
			context.takeScreenshot("23_stand_overview");
			context.runOnClient(client -> client.options.hideGui = false);
			server.runCommand("tp @a %f %f %f".formatted(front.x, front.y, front.z));
			context.waitTicks(5);
		}

		// By the handles: first the one in the front, then the one behind it
		take(context, 0, right, slotPosition(right, facing, 0, 1.88), 0b1110);
		take(context, 1, right, slotPosition(right, facing, 2, 1.88), 0b1010);
		// Two clicks on the front, although the front row is empty for the second one
		take(context, 2, left, slotPosition(left, facing, 1, 0.9), 0b1101);
		take(context, 3, left, slotPosition(left, facing, 1, 0.9), 0b0101);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(4));
		context.waitTicks(10);
		context.takeScreenshot("22_stand_taken_" + facing.getName());

		// Breaking the half without the loot has to drop everything as well
		int drops = server.computeOnServer(s -> {
			s.overworld().destroyBlock(facing.getAxis() == Direction.Axis.X ? left : right, true);
			return s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(left).minmax(new AABB(right)).inflate(1.5)).stream()
				.mapToInt(entity -> entity.getItem().getItem() instanceof UmbrellaItem ? 1 : entity.getItem().is(ModBlocks.UMBRELLA_STAND_ITEM) ? 100 : 10000).sum();
		});
		check(drops == 104, "Expected four umbrellas and one stand, found " + drops);
		context.waitTicks(3);
		check(context.computeOnClient(client -> client.level.getBlockState(left).isAir() && client.level.getBlockState(right).isAir()), "Half a stand is left");
		server.runCommand("kill @e[type=item]");
	}

	private static void take(ClientGameTestContext context, int hotbarSlot, BlockPos half, Vec3 target, int expectedSlots) {
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(hotbarSlot));
		context.waitTicks(3);
		click(context, target);
		check(context.computeOnClient(client -> client.player.getMainHandItem().getItem() instanceof UmbrellaItem), "No umbrella taken");
		int slots = context.computeOnClient(client -> getStand(client.level.getBlockEntity(half)).getOccupiedSlots());
		check(slots == expectedSlots, "Wrong umbrella taken, left: " + Integer.toBinaryString(slots));
	}

	private static Vec3 slotPosition(BlockPos half, Direction facing, int slot, double height) {
		Vec3 back = facing.getOpposite().getUnitVec3().scale(UmbrellaStandBlock.slotZ(slot) - 0.5);
		Vec3 left = facing.getClockWise().getUnitVec3().scale(UmbrellaStandBlock.slotX(slot) - 0.5);
		return Vec3.atBottomCenterOf(half).add(back).add(left).add(0.0, height, 0.0);
	}

	private static void click(ClientGameTestContext context, Vec3 target) {
		context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, target));
		context.waitTicks(2);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
	}

	private static UmbrellaStandBlockEntity getStand(Object blockEntity) {
		return (UmbrellaStandBlockEntity) blockEntity;
	}

	private static void checkHalf(ClientGameTestContext context, BlockPos pos, Direction facing, UmbrellaStandBlock.Part part) {
		BlockState state = context.computeOnClient(client -> client.level.getBlockState(pos));
		check(state.is(ModBlocks.UMBRELLA_STAND) && state.getValue(UmbrellaStandBlock.FACING) == facing && state.getValue(UmbrellaStandBlock.PART) == part,
			"Expected the " + part + " half facing " + facing + ", found " + state);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
