package io.github.kirisamepure.dontcatchacold.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.kirisamepure.dontcatchacold.compat.CrawlCompat;
import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.world.entity.player.Player;

@Mixin(Player.class)
abstract class PlayerMixin {
	/** Runs on both sides, so the server refuses to crawl as well. */
	@WrapMethod(method = "updatePlayerPose")
	private void dontcatchacold$refuseToCrawlWithUmbrella(Operation<Void> original) {
		Player player = (Player) (Object) this;

		if (CrawlCompat.LOADED && UmbrellaItem.isHeldBy(player)) {
			CrawlCompat.withoutCrawlRequest(player, original::call);
		} else {
			original.call();
		}
	}
}
