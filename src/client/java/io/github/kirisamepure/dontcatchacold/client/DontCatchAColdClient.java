package io.github.kirisamepure.dontcatchacold.client;

import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import io.github.kirisamepure.dontcatchacold.block.ModBlocks;
import io.github.kirisamepure.dontcatchacold.client.compat.CrawlClientCompat;
import io.github.kirisamepure.dontcatchacold.client.config.ClientConfig;
import io.github.kirisamepure.dontcatchacold.client.config.ConfigScreen;
import io.github.kirisamepure.dontcatchacold.client.rain.EyeWater;
import io.github.kirisamepure.dontcatchacold.client.rain.LensRain;
import io.github.kirisamepure.dontcatchacold.client.umbrella.RainbowName;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaAnimations;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaItemModel;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaStandOutline;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaStandRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.item.ItemModels;

public final class DontCatchAColdClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ItemModels.ID_MAPPER.put(DontCatchACold.id("umbrella"), UmbrellaItemModel.Unbaked.MAP_CODEC);
		BlockEntityRenderers.register(ModBlocks.UMBRELLA_STAND_ENTITY, UmbrellaStandRenderer::new);
		UmbrellaStandOutline.register();
		ClientConfig.load();
		// For players without Mod Menu. Scheduled, because the chat closes the current screen after the command.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(ClientCommandManager.literal(DontCatchACold.MOD_ID).executes(context -> {
				Minecraft minecraft = context.getSource().getClient();
				minecraft.schedule(() -> minecraft.setScreen(new ConfigScreen(null)));
				return 1;
			}))
		);
		RainbowName.register();
		CrawlClientCompat.register();
		// LensRain reads how far the umbrella is opened, so the order matters
		ClientTickEvents.END_CLIENT_TICK.register(UmbrellaAnimations::tick);
		ClientTickEvents.END_CLIENT_TICK.register(LensRain::tick);
		ClientTickEvents.END_CLIENT_TICK.register(EyeWater::tick);
	}
}
