package io.github.kirisamepure.dontcatchacold.block;

import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import io.github.kirisamepure.dontcatchacold.item.ModItems;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
	private static final ResourceLocation UMBRELLA_STAND_ID = DontCatchACold.id("umbrella_stand");

	public static final UmbrellaStandBlock UMBRELLA_STAND = Registry.register(
		BuiltInRegistries.BLOCK, UMBRELLA_STAND_ID,
		new UmbrellaStandBlock(BlockBehaviour.Properties.of()
			.setId(ResourceKey.create(Registries.BLOCK, UMBRELLA_STAND_ID))
			.mapColor(MapColor.COLOR_BLACK).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion().dynamicShape())
	);
	public static final Item UMBRELLA_STAND_ITEM = Registry.register(
		BuiltInRegistries.ITEM, UMBRELLA_STAND_ID,
		new BlockItem(UMBRELLA_STAND, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, UMBRELLA_STAND_ID)).useBlockDescriptionPrefix())
	);
	public static final BlockEntityType<UmbrellaStandBlockEntity> UMBRELLA_STAND_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, UMBRELLA_STAND_ID,
		FabricBlockEntityTypeBuilder.create(UmbrellaStandBlockEntity::new, UMBRELLA_STAND).build()
	);

	private ModBlocks() {
	}

	public static void register() {
		// Next to the umbrellas, and with the other furniture
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
			.register(entries -> entries.addAfter(ModItems.RAINBOW_UMBRELLA, UMBRELLA_STAND_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
			.register(entries -> entries.addAfter(Items.CHISELED_BOOKSHELF, UMBRELLA_STAND_ITEM));
	}
}
