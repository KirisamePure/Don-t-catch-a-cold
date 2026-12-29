package io.github.kirisamepure.dontcatchacold.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.player.Player;
import ru.fewizz.crawl.PlayerExtended;

/** Access to the optional <a href="https://github.com/fewizz/crawl">Crawl</a> mod. */
public final class CrawlCompat {
	public static final boolean LOADED = FabricLoader.getInstance().isModLoaded("crawl");

	private CrawlCompat() {
	}

	/**
	 * Runs the vanilla pose update as if the player was not asking to crawl. The request itself is kept, so that nothing
	 * has to be sent over the network again when the umbrella is put away. Being forced to crawl by a low ceiling still works.
	 */
	public static void withoutCrawlRequest(Player player, Runnable updatePose) {
		PlayerExtended crawler = (PlayerExtended) player;
		boolean requested = crawler.crawl_getRequestedCrawling();
		crawler.crawl_setRequestedCrawling(false);

		try {
			updatePose.run();
		} finally {
			crawler.crawl_setRequestedCrawling(requested);
		}
	}
}
