package io.github.kirisamepure.dontcatchacold.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

public class UmbrellaItem extends Item {
	public UmbrellaItem(Properties properties) {
		super(properties);
	}

	/** Whether the entity holds an umbrella in either hand. */
	public static boolean isHeldBy(LivingEntity entity) {
		return entity.getMainHandItem().getItem() instanceof UmbrellaItem
			|| entity.getOffhandItem().getItem() instanceof UmbrellaItem;
	}
}
