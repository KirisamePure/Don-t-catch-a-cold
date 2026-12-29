package io.github.kirisamepure.dontcatchacold;

import io.github.kirisamepure.dontcatchacold.item.ModItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;

public final class DontCatchACold implements ModInitializer {
	public static final String MOD_ID = "dontcatchacold";

	@Override
	public void onInitialize() {
		ModItems.register();
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
