package io.github.kirisamepure.dontcatchacold.client.umbrella;

import io.github.kirisamepure.dontcatchacold.item.RainbowUmbrellaItem;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/** Lets the colors of the rainbow scroll through the name of the rainbow umbrella. */
public final class RainbowName {
	private static final long PERIOD_MILLIS = 3000L;
	/** Part of the rainbow between two characters. */
	private static final float HUE_STEP = 0.07F;

	private static float phase;

	private RainbowName() {
	}

	public static void register() {
		RainbowUmbrellaItem.nameStyle = RainbowName::colorize;
	}

	/**
	 * Called once per frame. The phase must not change in between: the hotbar compares the names of the old and the new
	 * item every tick, and would start to show the name again whenever they are different.
	 */
	public static void nextFrame() {
		phase = Util.getMillis() % PERIOD_MILLIS / (float) PERIOD_MILLIS;
	}

	private static Component colorize(Component name) {
		// Also called by the integrated server, which should keep the translatable name
		if (!Minecraft.getInstance().isSameThread()) {
			return name;
		}

		MutableComponent rainbow = Component.empty();
		int[] characters = name.getString().codePoints().toArray();

		for (int i = 0; i < characters.length; i++) {
			int color = Mth.hsvToRgb(Mth.frac(i * HUE_STEP - phase), 0.7F, 1.0F);
			rainbow.append(Component.literal(Character.toString(characters[i])).withColor(color));
		}

		return rainbow;
	}
}
