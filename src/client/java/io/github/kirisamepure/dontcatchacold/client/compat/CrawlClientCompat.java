package io.github.kirisamepure.dontcatchacold.client.compat;

import io.github.kirisamepure.dontcatchacold.compat.CrawlCompat;
import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import ru.fewizz.crawl.client.CrawlClient;

/** Tells the player why they do not lie down, the pose itself is handled in {@link CrawlCompat}. */
public final class CrawlClientCompat {
	private static final Component MESSAGE = Component.translatable("message.dontcatchacold.no_crawling_with_umbrella");
	/** The action bar text fades out after 60 ticks. */
	private static final int REPEAT_TICKS = 40;

	private static int ticksUntilMessage;

	private CrawlClientCompat() {
	}

	public static void register() {
		if (CrawlCompat.LOADED) {
			// Has to run before the player ticks, which is where Crawl reads its key
			ClientTickEvents.START_CLIENT_TICK.register(CrawlClientCompat::tick);
		}
	}

	private static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;

		if (player == null || !CrawlClient.key.isDown() || !UmbrellaItem.isHeldBy(player) || !couldCrawl(player)) {
			ticksUntilMessage = 0;
			return;
		}

		if (ticksUntilMessage-- <= 0) {
			player.displayClientMessage(MESSAGE, true);
			ticksUntilMessage = REPEAT_TICKS;
		}

		if (CrawlClient.crawlToggled.get()) {
			// "Pressing" a toggled key again releases it. Otherwise the player would drop down as soon as the umbrella is gone.
			CrawlClient.key.setDown(true);
		}
	}

	private static boolean couldCrawl(LocalPlayer player) {
		return !player.isSpectator() && !player.isPassenger() && !player.getAbilities().flying && !player.isInWater();
	}
}
