package io.github.kirisamepure.dontcatchacold.client.umbrella;

import java.util.Set;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.kirisamepure.dontcatchacold.DontCatchACold;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the umbrella around the hand of its holder, with the pole along the Y axis. Everything is in blocks.
 * The canopy is built from the angles of its ribs, so it can be drawn in every state between closed and open.
 */
public final class UmbrellaRenderer implements SpecialModelRenderer<UmbrellaRenderer.State> {
	public static final UmbrellaRenderer INSTANCE = new UmbrellaRenderer();

	private static final ResourceLocation TEXTURE = DontCatchACold.id("textures/entity/umbrella.png");
	private static final float TEXTURE_WIDTH = 32.0F;
	private static final float TEXTURE_HEIGHT = 16.0F;
	private static final Region CANOPY = new Region(0, 0, 16, 16);
	private static final Region PLAIN = new Region(16, 0, 4, 4);
	private static final Region WATER = new Region(24, 0, 8, 8);

	private static final int WHITE = 0xFFFFFFFF;
	private static final int POLE_COLOR = 0xFFDCDCDC;
	/** Colors of the vanilla dyes, one per panel. */
	private static final int[] RAINBOW = {
		0xFFB02E26, 0xFFF9801D, 0xFFFED83D, 0xFF80C71F, 0xFF3AB3DA, 0xFF3C44AA, 0xFF8932B8, 0xFFF38BAA
	};
	private static final int TRANSPARENT_ALPHA = 0x58;
	private static final int TRANSPARENT_HEM_ALPHA = 0xA8;
	/** Thin streaks like the rain of vanilla, but a bit brighter to be visible in front of it. */
	private static final int WATER_COLOR = 0xA0B4CEFA;

	static final float TOP = 1.32F;
	private static final int SPOKES = 8;
	private static final int RINGS = 3;
	/** From the pole to the rim: top, side and a short hem. */
	private static final float[] SEGMENT_LENGTHS = {0.5F, 0.4F, 0.1F};
	/** Angles of the segments against the pole, in degrees. */
	private static final float[] OPEN_ANGLES = {76.0F, 50.0F, 12.0F};
	private static final float[] CLOSED_ANGLES = {5.0F, 2.0F, 0.0F};
	/** Width of a panel after each segment, relative to the widest place. Keeps the pixels of the texture square. */
	private static final float[] PANEL_WIDTHS = {0.06F, 0.62F, 0.97F, 1.0F};
	private static final float[] PANEL_V = {0.0F, 0.5F, 0.875F, 1.0F};

	/**
	 * In heavy rain the water runs down the ribs and drips from their ends, one drop closely after the other.
	 * Only a few drops fall from the fabric between them.
	 */
	private static final int RIB_STREAMS = 3;
	private static final int PANEL_STREAMS = 1;
	private static final int STREAMS = RIB_STREAMS + PANEL_STREAMS;
	/** Short time in which a drop swells at the rim. */
	private static final float SWELL_SECONDS = 0.1F;
	private static final float FALL_SECONDS = 0.3F;
	/** In blocks per second. Drops reach the ground at the end of the time. */
	private static final float START_SPEED = 2.5F;
	private static final float GRAVITY = 28.0F;
	/** Fast drops look like long streaks. */
	private static final float STREAK_SECONDS = 0.028F;
	private static final float MIN_WATER_DISTANCE = 0.75F;

	private UmbrellaRenderer() {
	}

	@Override
	public void submit(
		@Nullable State state, ItemDisplayContext context, PoseStack poseStack, SubmitNodeCollector collector,
		int light, int overlay, boolean foil, int outlineColor
	) {
		if (state == null) {
			return;
		}

		poseStack.pushPose();
		poseStack.translate(0.5F, 0.5F, 0.5F);
		Vector3f[][] canopy = shapeCanopy(state.openness());

		collector.submitCustomGeometry(poseStack, RenderType.entityCutout(TEXTURE), (pose, consumer) -> {
			Brush brush = new Brush(pose, consumer, light, overlay);
			drawFrame(brush, state);

			if (state.style() != UmbrellaStyle.TRANSPARENT) {
				drawCanopy(brush, canopy, state);
			}
		});

		if (state.style() == UmbrellaStyle.TRANSPARENT) {
			collector.submitCustomGeometry(poseStack, RenderType.entityTranslucent(TEXTURE), (pose, consumer) ->
				drawTransparentCanopy(new Brush(pose, consumer, light, overlay), canopy, state)
			);
		}

		if (state.wetness() > 0.0F && state.openness() > 0.9F) {
			Matrix4f toView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose());
			Vector3f down = findDown(state.firstPerson() ? toView : poseStack.last().pose());
			collector.submitCustomGeometry(poseStack, RenderType.entityTranslucent(TEXTURE), (pose, consumer) ->
				drawWater(new Brush(pose, consumer, light, overlay), canopy, down, state, toView)
			);
		}

		poseStack.popPose();
	}

	/** Positions of the fabric as [ring][spoke], the first ring is at the pole. */
	private static Vector3f[][] shapeCanopy(float openness) {
		Vector3f[][] canopy = new Vector3f[RINGS + 1][SPOKES];
		float radius = 0.045F;
		float y = TOP;

		for (int ring = 0; ring <= RINGS; ring++) {
			if (ring > 0) {
				float angle = Mth.lerp(openness, CLOSED_ANGLES[ring - 1], OPEN_ANGLES[ring - 1]) * Mth.DEG_TO_RAD;
				radius += SEGMENT_LENGTHS[ring - 1] * Mth.sin(angle);
				y -= SEGMENT_LENGTHS[ring - 1] * Mth.cos(angle);
			}

			for (int spoke = 0; spoke < SPOKES; spoke++) {
				float angle = Mth.TWO_PI * (spoke + 0.5F) / SPOKES;
				canopy[ring][spoke] = new Vector3f(Mth.sin(angle) * radius, y, Mth.cos(angle) * radius);
			}
		}

		return canopy;
	}

	private static void drawCanopy(Brush brush, Vector3f[][] canopy, State state) {
		for (int spoke = 0; spoke < SPOKES; spoke++) {
			// Every other panel is a bit darker, so that the shape is visible without any details
			int outside = state.style() == UmbrellaStyle.RAINBOW
				? RAINBOW[spoke] : ARGB.scaleRGB(ARGB.opaque(state.color()), spoke % 2 == 0 ? 1.0F : 0.88F);
			int inside = ARGB.scaleRGB(outside, 0.85F);

			for (int ring = 0; ring < RINGS; ring++) {
				drawPanel(brush, canopy, ring, spoke, outside, false);
				drawPanel(brush, canopy, ring, spoke, inside, true);
			}
		}
	}

	/** The translucent render type shows both sides of every face, but the back is dark. So the front has to be on the side of the viewer. */
	private static void drawTransparentCanopy(Brush brush, Vector3f[][] canopy, State state) {
		// Shaded faces would look like dirty instead of clear plastic
		brush.fixedNormal = new Vector3f(0.0F, 1.0F, 0.0F);

		for (int spoke = 0; spoke < SPOKES; spoke++) {
			int alpha = spoke % 2 == 0 ? TRANSPARENT_ALPHA : TRANSPARENT_ALPHA + 0x18;

			for (int ring = 0; ring < RINGS; ring++) {
				drawPanel(brush, canopy, ring, spoke, ARGB.color(ring == RINGS - 1 ? TRANSPARENT_HEM_ALPHA : alpha, state.color()), state.firstPerson());
			}
		}
	}

	private static void drawPanel(Brush brush, Vector3f[][] canopy, int ring, int spoke, int color, boolean inside) {
		int next = (spoke + 1) % SPOKES;
		Vector3f a = canopy[ring][spoke];
		Vector3f b = canopy[ring + 1][spoke];
		Vector3f c = canopy[ring + 1][next];
		Vector3f d = canopy[ring][next];
		float top = PANEL_WIDTHS[ring] * 0.5F;
		float bottom = PANEL_WIDTHS[ring + 1] * 0.5F;
		float v0 = PANEL_V[ring];
		float v1 = PANEL_V[ring + 1];

		if (inside) {
			// Light shines through the fabric, so the inside is lit like the outside
			Vector3f fixedNormal = brush.fixedNormal;
			brush.fixedNormal = fixedNormal != null ? fixedNormal : normal(a, b, c, d);
			brush.quad(CANOPY, color, d, 0.5F + top, v0, c, 0.5F + bottom, v1, b, 0.5F - bottom, v1, a, 0.5F - top, v0);
			brush.fixedNormal = fixedNormal;
		} else {
			brush.quad(CANOPY, color, a, 0.5F - top, v0, b, 0.5F - bottom, v1, c, 0.5F + bottom, v1, d, 0.5F + top, v0);
		}
	}

	/** Only a few plain boxes, like the models of vanilla entities. */
	private static void drawFrame(Brush brush, State state) {
		brush.color = POLE_COLOR;
		brush.beam(PLAIN, new Vector3f(0.0F, 0.12F, 0.0F), new Vector3f(0.0F, TOP, 0.0F), 0.03F);

		// Knob on the top
		brush.color = handleColor(state, 0);
		brush.beam(PLAIN, new Vector3f(0.0F, TOP - 0.03F, 0.0F), new Vector3f(0.0F, TOP + 0.09F, 0.0F), 0.05F);

		// Handle: four pieces along the grip, then the hook. Only the rainbow umbrella has different colors here.
		for (int i = 0; i < 4; i++) {
			brush.color = handleColor(state, i);
			brush.beam(PLAIN, new Vector3f(0.0F, 0.05F - i * 0.08F, 0.0F), new Vector3f(0.0F, 0.13F - i * 0.08F, 0.0F), 0.05F);
		}

		brush.color = handleColor(state, 4);
		brush.beam(PLAIN, new Vector3f(0.0F, -0.24F, -0.05F), new Vector3f(0.0F, -0.24F, 0.05F), 0.05F);
		brush.color = handleColor(state, 5);
		brush.beam(PLAIN, new Vector3f(0.0F, -0.24F, 0.05F), new Vector3f(0.0F, -0.24F, 0.2F), 0.05F);
		brush.color = handleColor(state, 6);
		brush.beam(PLAIN, new Vector3f(0.0F, -0.19F, 0.15F), new Vector3f(0.0F, -0.11F, 0.15F), 0.05F);
	}

	private static int handleColor(State state, int part) {
		return state.style() == UmbrellaStyle.RAINBOW ? RAINBOW[part] : ARGB.opaque(state.color());
	}

	private static void drawWater(Brush brush, Vector3f[][] canopy, Vector3f down, State state, Matrix4f toView) {
		Vector3f[] rim = canopy[RINGS];
		brush.color = WATER_COLOR;
		brush.fixedNormal = new Vector3f(0.0F, 1.0F, 0.0F);

		for (int i = 0; i < SPOKES * STREAMS; i++) {
			int spoke = i / STREAMS;
			boolean rib = i % STREAMS < RIB_STREAMS;
			float period = rib ? 0.5F + 0.25F * random(i, 1) : 1.3F + 1.2F * random(i, 1);
			float time = state.seconds() / period + random(i, 2);
			int cycle = Mth.floor(time);

			if (random(i, cycle + 3) > state.wetness()) {
				continue;
			}

			// Not in a regular rhythm: every drop starts at another moment of its cycle
			float age = (time - cycle) * period - random(i, cycle + 4) * (period - SWELL_SECONDS - FALL_SECONDS);

			if (age < 0.0F || age > SWELL_SECONDS + FALL_SECONDS) {
				continue;
			}

			float place = rib ? 0.0F : 0.15F + 0.7F * random(i, cycle + 5);
			Vector3f anchor = new Vector3f(rim[spoke]).lerp(rim[(spoke + 1) % SPOKES], place);

			if (state.firstPerson() && toView.transformPosition(anchor, new Vector3f()).z > -MIN_WATER_DISTANCE) {
				// Would cover too much of the view
				continue;
			}

			float width = (rib ? 0.008F : 0.0065F) * (0.8F + 0.4F * random(i, cycle + 6));
			float fall = age - SWELL_SECONDS;

			if (fall < 0.0F) {
				drop(brush, anchor, down, width, width * 4.0F * age / SWELL_SECONDS);
			} else {
				float speed = START_SPEED + GRAVITY * fall;
				Vector3f position = new Vector3f(down).mul(START_SPEED * fall + 0.5F * GRAVITY * fall * fall).add(anchor);
				drop(brush, position, down, width, speed * STREAK_SECONDS);
			}
		}
	}

	private static void drop(Brush brush, Vector3f top, Vector3f down, float halfWidth, float length) {
		brush.beam(WATER, top, new Vector3f(down).mul(length).add(top), halfWidth);
	}

	/** Direction of the falling drops in the space of the model. The first person hand moves with the view, so there it is the bottom of the screen. */
	private static Vector3f findDown(Matrix4f toWorldOrView) {
		return new Matrix3f(toWorldOrView).invert().transform(new Vector3f(0.0F, -1.0F, 0.0F)).normalize();
	}

	/** Uses the diagonals, so that it also works for quads with two equal corners. */
	private static Vector3f normal(Vector3fc a, Vector3fc b, Vector3fc c, Vector3fc d) {
		return new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b)).normalize();
	}

	private static float random(int a, int b) {
		int hash = a * 0x9E3779B1 ^ b * 0x85EBCA77;
		hash = (hash ^ hash >>> 15) * 0x2C1B3C6D;
		hash = (hash ^ hash >>> 12) * 0x297A2D39;
		return ((hash ^ hash >>> 15) & 0xFFFFFF) / (float) 0x1000000;
	}

	@Override
	public void getExtents(Set<Vector3f> extents) {
		extents.add(new Vector3f(-0.4F, 0.1F, -0.4F));
		extents.add(new Vector3f(1.4F, 1.8F, 1.4F));
	}

	@Override
	public State extractArgument(ItemStack stack) {
		return null;
	}

	/**
	 * @param openness from 0 (closed) to 1 (open)
	 * @param wetness from 0 to 1, how much water drips from the rim
	 */
	public record State(int color, UmbrellaStyle style, float openness, float wetness, float seconds, boolean firstPerson) {
	}

	/** An area of the texture in pixels. */
	private record Region(int x, int y, int width, int height) {
		float u(float u) {
			return (this.x + u * this.width) / TEXTURE_WIDTH;
		}

		float v(float v) {
			return (this.y + v * this.height) / TEXTURE_HEIGHT;
		}
	}

	private static final class Brush {
		private final PoseStack.Pose pose;
		private final VertexConsumer consumer;
		private final int light;
		private final int overlay;
		private int color = WHITE;
		/** Replaces the calculated normals for the lighting. */
		@Nullable
		private Vector3f fixedNormal;

		Brush(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay) {
			this.pose = pose;
			this.consumer = consumer;
			this.light = light;
			this.overlay = overlay;
		}

		/** Vertices have to be counter-clockwise when looking at the front. */
		void quad(
			Region region, int color, Vector3fc a, float ua, float va, Vector3fc b, float ub, float vb,
			Vector3fc c, float uc, float vc, Vector3fc d, float ud, float vd
		) {
			Vector3f normal = this.fixedNormal != null ? this.fixedNormal : normal(a, b, c, d);
			this.vertex(region, color, a, ua, va, normal);
			this.vertex(region, color, b, ub, vb, normal);
			this.vertex(region, color, c, uc, vc, normal);
			this.vertex(region, color, d, ud, vd, normal);
		}

		private void vertex(Region region, int color, Vector3fc position, float u, float v, Vector3f normal) {
			this.consumer.addVertex(this.pose, position.x(), position.y(), position.z())
				.setColor(color)
				.setUv(region.u(u), region.v(v))
				.setOverlay(this.overlay)
				.setLight(this.light)
				.setNormal(this.pose, normal.x, normal.y, normal.z);
		}

		/** A box around the line between two points. */
		void beam(Region region, Vector3f from, Vector3f to, float halfWidth) {
			Vector3f direction = new Vector3f(to).sub(from).normalize();
			Vector3f helper = Math.abs(direction.y) > 0.9F ? new Vector3f(0.0F, 0.0F, 1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
			Vector3f x = helper.cross(direction, new Vector3f()).normalize();
			Vector3f y = direction.cross(x, new Vector3f());
			x.mul(halfWidth);
			y.mul(halfWidth);

			Vector3f[] start = corners(from, x, y);
			Vector3f[] end = corners(to, x, y);

			for (int i = 0; i < 4; i++) {
				int next = (i + 1) % 4;
				this.quad(region, this.color, start[i], 0.0F, 1.0F, start[next], 1.0F, 1.0F, end[next], 1.0F, 0.0F, end[i], 0.0F, 0.0F);
			}

			this.quad(region, this.color, end[0], 0.0F, 0.0F, end[1], 1.0F, 0.0F, end[2], 1.0F, 0.25F, end[3], 0.0F, 0.25F);
			this.quad(region, this.color, start[3], 0.0F, 0.75F, start[2], 1.0F, 0.75F, start[1], 1.0F, 1.0F, start[0], 0.0F, 1.0F);
		}

		private static Vector3f[] corners(Vector3f center, Vector3f x, Vector3f y) {
			return new Vector3f[] {
				new Vector3f(center).sub(x).sub(y),
				new Vector3f(center).add(x).sub(y),
				new Vector3f(center).add(x).add(y),
				new Vector3f(center).sub(x).add(y)
			};
		}
	}
}
