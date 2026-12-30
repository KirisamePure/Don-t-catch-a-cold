package io.github.kirisamepure.dontcatchacold.client.umbrella;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Unlike "minecraft:special", this model knows who holds the item, which is needed for the opening animation.
 * The display transforms come from the base model.
 */
public final class UmbrellaItemModel implements ItemModel {
	private static final float RAIN_WETNESS = 0.7F;

	private final ModelRenderProperties properties;
	private final int color;
	private final UmbrellaStyle style;

	private UmbrellaItemModel(ModelRenderProperties properties, int color, UmbrellaStyle style) {
		this.properties = properties;
		this.color = color;
		this.style = style;
	}

	@Override
	public void update(
		ItemStackRenderState state, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext context,
		@Nullable ClientLevel level, @Nullable ItemOwner owner, int seed
	) {
		float openness = 1.0F;
		float wetness = 0.0F;
		float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		LivingEntity holder = owner == null ? null : owner.asLivingEntity();
		boolean firstPerson = context.firstPerson();
		boolean thirdPerson = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;

		if (holder != null && (firstPerson || thirdPerson)) {
			InteractionHand hand = context.leftHand() == (holder.getMainArm().getId() == 0)
				? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
			openness = UmbrellaAnimations.getOpenness(holder, hand, partialTick);
			wetness = UmbrellaAnimations.getWetness(holder, hand, partialTick);
		} else if (context == ItemDisplayContext.NONE) {
			// In an umbrella stand
			openness = 0.0F;
		}

		if (level != null) {
			// The streams have gaps in normal rain
			wetness *= Mth.lerp(level.getThunderLevel(partialTick), RAIN_WETNESS, 1.0F);
		}

		float seconds = UmbrellaAnimations.getSeconds(partialTick);
		UmbrellaRenderer.State umbrella = new UmbrellaRenderer.State(this.color, this.style, openness, wetness, seconds, firstPerson);

		state.appendModelIdentityElement(this);
		state.appendModelIdentityElement(umbrella);
		state.setAnimated();
		ItemStackRenderState.LayerRenderState layer = state.newLayer();
		layer.setExtents(() -> new Vector3f[] {new Vector3f(-0.4F, 0.1F, -0.4F), new Vector3f(1.4F, 1.8F, 1.4F)});
		layer.setupSpecialModel(UmbrellaRenderer.INSTANCE, umbrella);
		this.properties.applyToLayer(layer, context);
	}

	public record Unbaked(ResourceLocation base, int color, UmbrellaStyle style) implements ItemModel.Unbaked {
		public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			ResourceLocation.CODEC.fieldOf("base").forGetter(Unbaked::base),
			ExtraCodecs.RGB_COLOR_CODEC.fieldOf("color").forGetter(Unbaked::color),
			UmbrellaStyle.CODEC.optionalFieldOf("style", UmbrellaStyle.SOLID).forGetter(Unbaked::style)
		).apply(instance, Unbaked::new));

		@Override
		public void resolveDependencies(Resolver resolver) {
			resolver.markDependency(this.base);
		}

		@Override
		public ItemModel bake(BakingContext context) {
			ResolvedModel model = context.blockModelBaker().getModel(this.base);
			return new UmbrellaItemModel(
				ModelRenderProperties.fromResolvedModel(context.blockModelBaker(), model, model.getTopTextureSlots()),
				this.color, this.style
			);
		}

		@Override
		public MapCodec<Unbaked> type() {
			return MAP_CODEC;
		}
	}
}
