package io.github.kirisamepure.dontcatchacold.block;

import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ListBackedContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One half of an umbrella stand. */
public class UmbrellaStandBlockEntity extends BlockEntity implements ListBackedContainer {
	private final NonNullList<ItemStack> items = NonNullList.withSize(UmbrellaStandBlock.SLOTS, ItemStack.EMPTY);

	public UmbrellaStandBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.UMBRELLA_STAND_ENTITY, pos, state);
	}

	/** One bit per slot. */
	public int getOccupiedSlots() {
		int slots = 0;

		for (int slot = 0; slot < this.items.size(); slot++) {
			if (!this.items.get(slot).isEmpty()) {
				slots |= 1 << slot;
			}
		}

		return slots;
	}

	@Override
	public NonNullList<ItemStack> getItems() {
		return this.items;
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public boolean acceptsItemType(ItemStack stack) {
		return stack.getItem() instanceof UmbrellaItem;
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	/** The umbrellas are visible, so every change has to reach the clients. */
	@Override
	public void setChanged() {
		super.setChanged();

		if (this.level != null && !this.level.isClientSide()) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.items.clear();
		ContainerHelper.loadAllItems(input, this.items);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, this.items, true);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return this.saveCustomOnly(registries);
	}
}
