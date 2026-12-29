package io.github.kirisamepure.dontcatchacold.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

public class UmbrellaItem extends Item {
	private final DyeColor color;

	public UmbrellaItem(DyeColor color, Properties properties) {
		super(properties);
		this.color = color;
	}

	public DyeColor getColor() {
		return this.color;
	}

	/** Whether the entity holds an umbrella in either hand. */
	public static boolean isHeldBy(LivingEntity entity) {
		return entity.getMainHandItem().getItem() instanceof UmbrellaItem
			|| entity.getOffhandItem().getItem() instanceof UmbrellaItem;
	}
}
