package io.github.kirisamepure.dontcatchacold.client.rain;

import java.util.OptionalInt;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import io.github.kirisamepure.dontcatchacold.client.config.ClientConfig;
import io.github.kirisamepure.dontcatchacold.client.umbrella.UmbrellaAnimations;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FogType;

/** Raindrops that hit the lens and bend the picture behind them. */
public final class LensRain {
	private static final float RAIN_INTENSITY = 0.8F;
	private static final float THUNDER_INTENSITY = 1.0F;
	/** What is left of the effect below an open umbrella. */
	private static final float UMBRELLA_FACTOR = 0.1F;
	/** Per tick: the lens gets wet faster than it dries. */
	private static final float WETTING_SPEED = 0.05F;
	private static final float DRYING_SPEED = 0.025F;
	/** The time starts over after an hour to keep the precision in the shader. */
	private static final int TIME_WRAP_TICKS = 72000;

	private static final ResourceLocation SHADER = DontCatchACold.id("core/lens_rain");
	private static final RenderPipeline PIPELINE = RenderPipelines.register(
		RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
			.withLocation(DontCatchACold.id("pipeline/lens_rain"))
			.withVertexShader(ResourceLocation.withDefaultNamespace("core/screenquad"))
			.withFragmentShader(SHADER)
			.withSampler("InSampler")
			.withUniform("LensRain", UniformType.UNIFORM_BUFFER)
			.build()
	);
	private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec2().putFloat().putFloat().get();

	private static float intensity;
	private static float oldIntensity;
	private static int ticks;

	private static MappableRingBuffer uniforms;
	private static TextureTarget scene;

	private LensRain() {
	}

	public static float getIntensity() {
		return intensity;
	}

	static boolean isDisabledFor(Player player) {
		return ClientConfig.get().disableLensRainInCreative && player.isCreative();
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			intensity = oldIntensity = 0.0F;
			return;
		}

		if (minecraft.isPaused()) {
			return;
		}

		ticks = (ticks + 1) % TIME_WRAP_TICKS;
		oldIntensity = intensity;
		float target = findTargetIntensity(minecraft);
		intensity = target > intensity ? Math.min(target, intensity + WETTING_SPEED) : Math.max(target, intensity - DRYING_SPEED);
	}

	private static float findTargetIntensity(Minecraft minecraft) {
		Camera camera = minecraft.gameRenderer.getMainCamera();

		if (isDisabledFor(minecraft.player)) {
			return 0.0F;
		}

		// Checks the biome and the roof as well, so there are no drops in deserts, in snow or inside of houses
		if (!camera.isInitialized() || !minecraft.level.isRainingAt(camera.getBlockPosition())) {
			return 0.0F;
		}

		float weather = minecraft.level.getRainLevel(1.0F)
			* Mth.lerp(minecraft.level.getThunderLevel(1.0F), RAIN_INTENSITY, THUNDER_INTENSITY);
		return weather * Mth.lerp(UmbrellaAnimations.getCover(minecraft.player), 1.0F, UMBRELLA_FACTOR);
	}

	public static void render(DeltaTracker deltaTracker) {
		float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
		float currentIntensity = Mth.lerp(partialTick, oldIntensity, intensity);
		Minecraft minecraft = Minecraft.getInstance();

		if (currentIntensity <= 0.001F || minecraft.gameRenderer.getMainCamera().getFluidInCamera() != FogType.NONE) {
			return;
		}

		RenderTarget main = minecraft.getMainRenderTarget();

		if (scene == null) {
			scene = new TextureTarget("Lens rain scene", main.width, main.height, false);
			uniforms = new MappableRingBuffer(() -> "Lens rain uniforms", GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM, UNIFORM_SIZE);
		} else if (scene.width != main.width || scene.height != main.height) {
			scene.resize(main.width, main.height);
		}

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.copyTextureToTexture(main.getColorTexture(), scene.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
		scene.setFilterMode(FilterMode.LINEAR);

		try (GpuBuffer.MappedView view = encoder.mapBuffer(uniforms.currentBuffer(), false, true)) {
			Std140Builder.intoBuffer(view.data())
				.putVec2(main.width, main.height)
				.putFloat((ticks + partialTick) / 20.0F)
				.putFloat(currentIntensity);
		}

		try (RenderPass pass = encoder.createRenderPass(() -> "Lens rain", main.getColorTextureView(), OptionalInt.empty())) {
			pass.setPipeline(PIPELINE);
			pass.setUniform("LensRain", uniforms.currentBuffer());
			pass.bindSampler("InSampler", scene.getColorTextureView());
			pass.draw(0, 3);
		}

		uniforms.rotate();
	}
}
