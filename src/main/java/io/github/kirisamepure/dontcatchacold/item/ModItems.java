package io.github.kirisamepure.dontcatchacold.item;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ModItems {
	/** Same order as the colored blocks in the vanilla creative tabs. */
	private static final List<DyeColor> CREATIVE_ORDER = List.of(
		DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK,
		DyeColor.BROWN, DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW,
		DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE,
		DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK
	);

	public static final Map<DyeColor, UmbrellaItem> UMBRELLAS = registerUmbrellas();

	public static final UmbrellaItem TRANSPARENT_UMBRELLA = registerUmbrella("transparent", UmbrellaItem::new);
	public static final UmbrellaItem RAINBOW_UMBRELLA = registerUmbrella("rainbow", RainbowUmbrellaItem::new);

	private ModItems() {
	}

	public static void register() {
		List<ItemStack> umbrellas = Stream.concat(
			CREATIVE_ORDER.stream().map(UMBRELLAS::get), Stream.of(TRANSPARENT_UMBRELLA, RAINBOW_UMBRELLA)
		).map(ItemStack::new).toList();
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
			.register(entries -> entries.addAfter(Items.LEAD, umbrellas));
	}

	private static Map<DyeColor, UmbrellaItem> registerUmbrellas() {
		Map<DyeColor, UmbrellaItem> umbrellas = new EnumMap<>(DyeColor.class);

		for (DyeColor color : DyeColor.values()) {
			umbrellas.put(color, registerUmbrella(color.getName(), UmbrellaItem::new));
		}

		return Collections.unmodifiableMap(umbrellas);
	}

	private static UmbrellaItem registerUmbrella(String variant, Function<Item.Properties, UmbrellaItem> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DontCatchACold.id(variant + "_umbrella"));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(1)));
	}
}
