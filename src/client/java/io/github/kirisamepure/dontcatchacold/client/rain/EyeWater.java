package io.github.kirisamepure.dontcatchacold.client.rain;

import java.util.OptionalInt;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaAnimations;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Without an umbrella, rain gets into the eyes from time to time: the player flinches and the view is blurry until they blink. */
public final class EyeWater {
	/** Time in the rain until the next water gets into the eyes. Passes faster in a thunderstorm and while sprinting. */
	private static final int MIN_INTERVAL = 160;
	private static final int MAX_INTERVAL = 400;
	private static final float THUNDER_SPEED = 2.5F;
	private static final float SPRINTING_SPEED = 1.6F;

	/** Time in which the view turns away, and how far in degrees. */
	private static final float FLINCH_TICKS = 3.0F;
	private static final float MIN_FLINCH_YAW = 4.0F;
	private static final float MAX_FLINCH_YAW = 9.0F;
	private static final float MIN_FLINCH_PITCH = 1.5F;
	private static final float MAX_FLINCH_PITCH = 4.5F;
	/** Entity.turn expects the movement of the mouse. */
	private static final float DEGREES_PER_TURN = 0.15F;

	private static final int MIN_BLURRY_TICKS = 8;
	private static final int MAX_BLURRY_TICKS = 20;
	private static final int CLOSING_TICKS = 2;
	private static final int CLOSED_TICKS = 1;
	private static final int OPENING_TICKS = 3;
	/** What is left of the blur when the eyes start to open again. */
	private static final float BLUR_AFTER_BLINK = 0.5F;
	/** Per tick, when an umbrella ends the effect early. */
	private static final float RECOVERY_SPEED = 0.2F;

	/** The time starts over after an hour to keep the precision in the shader. */
	private static final int TIME_WRAP_TICKS = 72000;

	/** The blurred picture does not need the full resolution. Has to match the shader. */
	private static final int DOWNSCALE = 4;
	private static final RenderPipeline DOWNSCALE_PIPELINE = RenderPipelines.register(
		RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
			.withLocation(DontCatchACold.id("pipeline/eye_water_downscale"))
			.withVertexShader(ResourceLocation.withDefaultNamespace("core/screenquad"))
			.withFragmentShader(DontCatchACold.id("core/eye_water_downscale"))
			.withSampler("InSampler")
			.build()
	);
	private static final RenderPipeline PIPELINE = RenderPipelines.register(
		RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
			.withLocation(DontCatchACold.id("pipeline/eye_water"))
			.withVertexShader(ResourceLocation.withDefaultNamespace("core/screenquad"))
			.withFragmentShader(DontCatchACold.id("core/eye_water"))
			.withSampler("BlurSampler")
			.withUniform("EyeWater", UniformType.UNIFORM_BUFFER)
			.withBlend(BlendFunction.TRANSLUCENT)
			.build()
	);
	private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec2().putFloat().putFloat().putFloat().get();

	private static final RandomSource RANDOM = RandomSource.create();

	private static float countdown = nextInterval();
	/** Ticks since the water got into the eyes, or -1. */
	private static int age = -1;
	private static int blinkStart;
	private static float flinchYaw;
	private static float flinchPitch;
	/** How much of the flinch has already been added to the rotation of the player, from 0 to 1. */
	private static float flinched;
	private static int ticks;
	private static float blur;
	private static float oldBlur;
	private static float lids;
	private static float oldLids;

	private static MappableRingBuffer uniforms;
	private static TextureTarget small;

	private EyeWater() {
	}

	/** From 0 (clear) to 1. */
	public static float getBlur() {
		return blur;
	}

	/** From 0 (open) to 1 (closed). */
	public static float getLids() {
		return lids;
	}

	public static void tick(Minecraft minecraft) {
		LocalPlayer player = minecraft.player;

		if (minecraft.level == null || player == null) {
			age = -1;
			blur = oldBlur = lids = oldLids = 0.0F;
			return;
		}

		if (minecraft.isPaused()) {
			return;
		}

		ticks = (ticks + 1) % TIME_WRAP_TICKS;
		oldBlur = blur;
		oldLids = lids;

		if (!canGetWater(minecraft, player)) {
			age = -1;
			countdown = nextInterval();
			blur = Math.max(0.0F, blur - RECOVERY_SPEED);
			lids = Math.max(0.0F, lids - RECOVERY_SPEED);
			return;
		}

		if (age < 0) {
			blur = lids = 0.0F;

			// Checks the biome and the roof as well
			if (minecraft.level.isRainingAt(BlockPos.containing(player.getEyePosition()))) {
				countdown -= Mth.lerp(minecraft.level.getThunderLevel(1.0F), 1.0F, THUNDER_SPEED)
					* (player.isSprinting() ? SPRINTING_SPEED : 1.0F);
			}

			if (countdown > 0.0F) {
				return;
			}

			age = 0;
			blinkStart = RANDOM.nextIntBetweenInclusive(MIN_BLURRY_TICKS, MAX_BLURRY_TICKS);
			flinchYaw = randomAngle(MIN_FLINCH_YAW, MAX_FLINCH_YAW);
			flinchPitch = randomAngle(MIN_FLINCH_PITCH, MAX_FLINCH_PITCH);
			flinched = 0.0F;
			// Blurry at once
			oldBlur = 1.0F;
		}

		age++;
		int blink = age - blinkStart;
		int opening = blink - CLOSING_TICKS - CLOSED_TICKS;

		if (opening <= 0) {
			blur = 1.0F;
			lids = Mth.clamp((float) blink / CLOSING_TICKS, 0.0F, 1.0F);
		} else {
			// The blink wipes the water away
			float closed = 1.0F - (float) opening / OPENING_TICKS;
			blur = BLUR_AFTER_BLINK * closed;
			lids = closed * closed;

			if (opening == OPENING_TICKS) {
				age = -1;
				countdown = nextInterval();
			}
		}
	}

	private static boolean canGetWater(Minecraft minecraft, LocalPlayer player) {
		return minecraft.options.getCameraType().isFirstPerson()
			&& player.isAlive() && !player.isSpectator() && !player.isUnderWater()
			&& !LensRain.isDisabledFor(player)
			&& UmbrellaAnimations.getCover(player) <= 0.0F;
	}

	private static float randomAngle(float min, float max) {
		float angle = Mth.randomBetween(RANDOM, min, max);
		return RANDOM.nextBoolean() ? angle : -angle;
	}

	/** Called for every frame. Turns the player in small steps like the mouse does, so they can still look around meanwhile. */
	public static void turnPlayer(DeltaTracker deltaTracker) {
		LocalPlayer player = Minecraft.getInstance().player;

		if (player == null || age < 0 || flinched >= 1.0F) {
			return;
		}

		float time = age - 1 + deltaTracker.getGameTimeDeltaPartialTick(false);
		float remaining = 1.0F - Mth.clamp(time / FLINCH_TICKS, 0.0F, 1.0F);
		// Starts fast and slows down
		float progress = 1.0F - remaining * remaining;
		float step = (progress - flinched) / DEGREES_PER_TURN;

		if (step > 0.0F) {
			player.turn(flinchYaw * step, flinchPitch * step);
			flinched = progress;
		}
	}

	private static float nextInterval() {
		return RANDOM.nextIntBetweenInclusive(MIN_INTERVAL, MAX_INTERVAL);
	}

	public static void render(DeltaTracker deltaTracker) {
		float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
		float currentBlur = Mth.lerp(partialTick, oldBlur, blur);
		float currentLids = Mth.lerp(partialTick, oldLids, lids);

		if (currentBlur <= 0.001F && currentLids <= 0.001F) {
			return;
		}

		RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
		int width = Math.max(1, main.width / DOWNSCALE);
		int height = Math.max(1, main.height / DOWNSCALE);

		if (small == null) {
			small = new TextureTarget("Eye water blur", width, height, false);
			uniforms = new MappableRingBuffer(() -> "Eye water uniforms", GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM, UNIFORM_SIZE);
		} else if (small.width != width || small.height != height) {
			small.resize(width, height);
		}

		small.setFilterMode(FilterMode.LINEAR);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

		try (RenderPass pass = encoder.createRenderPass(() -> "Eye water downscale", small.getColorTextureView(), OptionalInt.empty())) {
			pass.setPipeline(DOWNSCALE_PIPELINE);
			pass.bindSampler("InSampler", main.getColorTextureView());
			pass.draw(0, 3);
		}

		try (GpuBuffer.MappedView view = encoder.mapBuffer(uniforms.currentBuffer(), false, true)) {
			Std140Builder.intoBuffer(view.data())
				.putVec2(main.width, main.height)
				.putFloat((ticks + partialTick) / 20.0F)
				.putFloat(currentBlur)
				.putFloat(currentLids);
		}

		try (RenderPass pass = encoder.createRenderPass(() -> "Eye water", main.getColorTextureView(), OptionalInt.empty())) {
			pass.setPipeline(PIPELINE);
			pass.setUniform("EyeWater", uniforms.currentBuffer());
			pass.bindSampler("BlurSampler", small.getColorTextureView());
			pass.draw(0, 3);
		}

		uniforms.rotate();
	}
}
