package io.github.kirisamepure.dontcatchacold.item;

import java.util.function.UnaryOperator;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public class RainbowUmbrellaItem extends UmbrellaItem {
	/** Set by the client, because the server neither knows the language of the player nor the current frame. */
	public static UnaryOperator<Component> nameStyle = UnaryOperator.identity();

	public RainbowUmbrellaItem(Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		return nameStyle.apply(super.getName(stack));
	}
}
