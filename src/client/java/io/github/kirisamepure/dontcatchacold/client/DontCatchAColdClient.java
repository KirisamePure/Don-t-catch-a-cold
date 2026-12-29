package io.github.kirisamepure.dontcatchacold.client;

import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import io.github.kirisamepure.dontcatchacold.client.compat.CrawlClientCompat;
import io.github.kirisamepure.dontcatchacold.client.rain.LensRain;
import io.github.kirisamepure.dontcatchacold.client.umbrella.RainbowName;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaAnimations;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaItemModel;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.renderer.item.ItemModels;

public final class DontCatchAColdClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ItemModels.ID_MAPPER.put(DontCatchACold.id("umbrella"), UmbrellaItemModel.Unbaked.MAP_CODEC);
		RainbowName.register();
		CrawlClientCompat.register();
		// LensRain reads how far the umbrella is opened, so the order matters
		ClientTickEvents.END_CLIENT_TICK.register(UmbrellaAnimations::tick);
		ClientTickEvents.END_CLIENT_TICK.register(LensRain::tick);
	}
}
