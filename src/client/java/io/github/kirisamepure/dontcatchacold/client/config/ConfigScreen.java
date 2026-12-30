package io.github.kirisamepure.dontcatchacold.client.config;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

public class ConfigScreen extends OptionsSubScreen {
	public ConfigScreen(@Nullable Screen parent) {
		super(parent, Minecraft.getInstance().options, Component.translatable("options.dontcatchacold.title"));
	}

	@Override
	protected void addOptions() {
		ClientConfig config = ClientConfig.get();
		this.list.addBig(OptionInstance.createBoolean(
			"options.dontcatchacold.disable_lens_rain_in_creative",
			OptionInstance.cachedConstantTooltip(Component.translatable("options.dontcatchacold.disable_lens_rain_in_creative.tooltip")),
			config.disableLensRainInCreative,
			value -> {
				config.disableLensRainInCreative = value;
				config.save();
			}
		));
	}
}
