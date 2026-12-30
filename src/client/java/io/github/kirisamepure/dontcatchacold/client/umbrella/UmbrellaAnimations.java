package io.github.kirisamepure.dontcatchacold.client.umbrella;

import java.util.HashMap;
import java.util.Map;

import io.github.kirisamepure.dontcatchacold.item.UmbrellaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Tracks for every visible player how far their umbrellas are opened and how wet they are. */
public final class UmbrellaAnimations {
	/** Time for the hand to come up after switching to the umbrella. */
	private static final int OPENING_DELAY = 4;
	private static final int OPENING_TICKS = 9;
	private static final int TIME_WRAP_TICKS = 72000;

	private static final Map<Integer, Hands> PLAYERS = new HashMap<>();
	private static ClientLevel level;
	/** Unlike the game time of the level, this is never corrected by the server, which would make the drops jump. */
	private static int ticks;

	private UmbrellaAnimations() {
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.level != level) {
			level = minecraft.level;
			PLAYERS.clear();
		}

		if (level == null || minecraft.isPaused()) {
			return;
		}

		ticks = (ticks + 1) % TIME_WRAP_TICKS;
		PLAYERS.keySet().removeIf(id -> !(level.getEntity(id) instanceof Player));

		for (Player player : level.players()) {
			boolean rainedOn = level.isRainingAt(BlockPos.containing(player.getX(), player.getBoundingBox().maxY, player.getZ()));
			// The selected slot is only synchronized for the local player
			int slot = player == minecraft.player ? player.getInventory().getSelectedSlot() : 0;
			Hands hands = PLAYERS.computeIfAbsent(player.getId(), id -> new Hands());
			hands.main.tick(player.getMainHandItem(), slot, rainedOn);
			hands.off.tick(player.getOffhandItem(), 0, rainedOn);
		}
	}

	public static float getSeconds(float partialTick) {
		return (ticks + partialTick) / 20.0F;
	}

	/** Goes from 0 to 1, and slightly above for a moment when the umbrella snaps open. */
	public static float getOpenness(LivingEntity entity, InteractionHand hand, float partialTick) {
		if (!(entity instanceof Player)) {
			return 1.0F;
		}

		Hands hands = PLAYERS.get(entity.getId());
		return hands == null ? 0.0F : hands.get(hand).openness(partialTick);
	}

	public static float getWetness(LivingEntity entity, InteractionHand hand, float partialTick) {
		Hands hands = PLAYERS.get(entity.getId());
		return hands == null ? 0.0F : hands.get(hand).wetness(partialTick);
	}

	/** How much the entity is protected by an umbrella in any hand, from 0 to 1. */
	public static float getCover(LivingEntity entity) {
		float cover = 0.0F;

		for (InteractionHand hand : InteractionHand.values()) {
			if (entity.getItemInHand(hand).getItem() instanceof UmbrellaItem) {
				cover = Math.max(cover, getOpenness(entity, hand, 1.0F));
			}
		}

		return Mth.clamp(cover, 0.0F, 1.0F);
	}

	private record Hands(Hand main, Hand off) {
		Hands() {
			this(new Hand(), new Hand());
		}

		Hand get(InteractionHand hand) {
			return hand == InteractionHand.MAIN_HAND ? this.main : this.off;
		}
	}

	private static final class Hand {
		private Item item;
		private int slot;
		private int ticks;
		private int oldTicks;
		private float wetness;
		private float oldWetness;

		void tick(ItemStack stack, int slot, boolean rainedOn) {
			if (!(stack.getItem() instanceof UmbrellaItem)) {
				this.item = null;
				this.ticks = this.oldTicks = 0;
				this.wetness = this.oldWetness = 0.0F;
				return;
			}

			if (this.item != stack.getItem() || this.slot != slot) {
				this.item = stack.getItem();
				this.slot = slot;
				this.ticks = this.oldTicks = 0;
			} else {
				this.oldTicks = this.ticks;
				this.ticks = Math.min(this.ticks + 1, OPENING_DELAY + OPENING_TICKS);
			}

			this.oldWetness = this.wetness;
			// Gets wet quickly, but keeps dripping for some seconds after the rain
			this.wetness = Mth.clamp(this.wetness + (rainedOn ? 0.05F : -0.008F), 0.0F, 1.0F);
		}

		float openness(float partialTick) {
			float x = Mth.clamp((Mth.lerp(partialTick, this.oldTicks, this.ticks) - OPENING_DELAY) / OPENING_TICKS, 0.0F, 1.0F) - 1.0F;
			// Ease out with a small overshoot, like a spring loaded umbrella
			return 1.0F + 2.4F * x * x * x + 1.4F * x * x;
		}

		float wetness(float partialTick) {
			return Mth.lerp(partialTick, this.oldWetness, this.wetness);
		}
	}
}
