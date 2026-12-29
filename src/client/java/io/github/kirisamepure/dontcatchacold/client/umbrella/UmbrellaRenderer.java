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
	private static final float TEXTURE_WIDTH = 64.0F;
	private static final float TEXTURE_HEIGHT = 32.0F;
	private static final Region CANOPY = new Region(0, 0, 32, 32);
	private static final Region METAL = new Region(32, 0, 8, 32);
	private static final Region WOOD = new Region(40, 0, 8, 32);
	private static final Region WATER = new Region(48, 0, 8, 8);

	private static final int WHITE = 0xFFFFFFFF;
	private static final int WATER_COLOR = 0xE8D8EEFF;

	private static final float TOP = 1.32F;
	private static final int RIBS = 8;
	/** Two per panel, so that the fabric can fold in between the ribs. */
	private static final int SPOKES = RIBS * 2;
	private static final int RINGS = 4;
	private static final float SEGMENT_LENGTH = 0.24F;
	/** Angles of the rib segments against the pole, in degrees. */
	private static final float[] OPEN_ANGLES = {83.0F, 70.0F, 55.0F, 40.0F};
	private static final float[] CLOSED_ANGLES = {5.0F, 3.0F, 2.0F, 1.0F};
	private static final int STRETCHER_RING = 2;
	private static final float STRETCHER_LENGTH = 0.46F;
	private static final float RIB_INSET = 0.022F;

	/** Beads of water along the rim, per spoke. */
	private static final int BEADS = 3;
	private static final float FALL_DISTANCE = 0.9F;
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
			drawFrame(brush, canopy);
			drawCanopy(brush, canopy, state.color());
		});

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
		float radius = 0.03F;
		float y = TOP;
		// Fabric between the ribs hangs inwards until it is stretched
		float fold = Mth.lerp(Math.min(openness, 1.0F), 0.8F, Mth.cos(Mth.PI / RIBS) * 1.01F);

		for (int ring = 0; ring <= RINGS; ring++) {
			if (ring > 0) {
				float angle = Mth.lerp(openness, CLOSED_ANGLES[ring - 1], OPEN_ANGLES[ring - 1]) * Mth.DEG_TO_RAD;
				radius += SEGMENT_LENGTH * Mth.sin(angle);
				y -= SEGMENT_LENGTH * Mth.cos(angle);
			}

			for (int spoke = 0; spoke < SPOKES; spoke++) {
				boolean rib = spoke % 2 == 0;
				float angle = Mth.TWO_PI * (spoke + 0.5F) / SPOKES;
				float r = rib ? radius : radius * fold;
				// Rim is curved upwards between the ribs
				float lift = !rib && ring == RINGS ? 0.05F * openness : 0.0F;
				canopy[ring][spoke] = new Vector3f(Mth.sin(angle) * r, y + lift, Mth.cos(angle) * r);
			}
		}

		return canopy;
	}

	private static void drawCanopy(Brush brush, Vector3f[][] canopy, int color) {
		int outside = ARGB.opaque(color);
		int inside = ARGB.scaleRGB(outside, 0.82F);

		for (int ring = 0; ring < RINGS; ring++) {
			float v0 = (float) ring / RINGS;
			float v1 = (float) (ring + 1) / RINGS;

			for (int spoke = 0; spoke < SPOKES; spoke++) {
				int next = (spoke + 1) % SPOKES;
				float u0 = spoke % 2 * 0.5F;
				float u1 = u0 + 0.5F;
				Vector3f a = canopy[ring][spoke];
				Vector3f b = canopy[ring + 1][spoke];
				Vector3f c = canopy[ring + 1][next];
				Vector3f d = canopy[ring][next];
				brush.quad(CANOPY, outside, a, u0, v0, b, u0, v1, c, u1, v1, d, u1, v0);
				// Light shines through the fabric, so the inside is lit like the outside
				brush.fixedNormal = normal(a, b, c, d);
				brush.quad(CANOPY, inside, d, u1, v0, c, u1, v1, b, u0, v1, a, u0, v0);
				brush.fixedNormal = null;
			}
		}
	}

	private static void drawFrame(Brush brush, Vector3f[][] canopy) {
		// Pole and tip
		brush.beam(METAL, new Vector3f(0.0F, 0.1F, 0.0F), new Vector3f(0.0F, TOP + 0.02F, 0.0F), 0.016F);
		brush.beam(METAL, new Vector3f(0.0F, TOP - 0.03F, 0.0F), new Vector3f(0.0F, TOP + 0.03F, 0.0F), 0.03F);
		brush.beam(METAL, new Vector3f(0.0F, TOP + 0.03F, 0.0F), new Vector3f(0.0F, TOP + 0.13F, 0.0F), 0.015F);

		// Handle with a hook
		brush.beam(WOOD, new Vector3f(0.0F, -0.22F, 0.0F), new Vector3f(0.0F, 0.12F, 0.0F), 0.03F);
		brush.beam(WOOD, new Vector3f(0.0F, -0.255F, -0.035F), new Vector3f(0.0F, -0.255F, 0.165F), 0.03F);
		brush.beam(WOOD, new Vector3f(0.0F, -0.22F, 0.13F), new Vector3f(0.0F, -0.13F, 0.13F), 0.03F);

		// The runner slides up the pole while the stretchers push the ribs outwards
		Vector3f joint = canopy[STRETCHER_RING][0];
		float distance = Mth.sqrt(joint.x * joint.x + joint.z * joint.z);
		float runner = joint.y - Mth.sqrt(Math.max(0.0F, STRETCHER_LENGTH * STRETCHER_LENGTH - distance * distance));
		brush.beam(METAL, new Vector3f(0.0F, runner - 0.05F, 0.0F), new Vector3f(0.0F, runner + 0.03F, 0.0F), 0.032F);

		for (int spoke = 0; spoke < SPOKES; spoke += 2) {
			for (int ring = 0; ring < RINGS; ring++) {
				brush.beam(METAL, inset(canopy[ring][spoke]), inset(canopy[ring + 1][spoke]), 0.008F);
			}

			brush.beam(METAL, new Vector3f(0.0F, runner, 0.0F), inset(canopy[STRETCHER_RING][spoke]), 0.007F);
		}
	}

	/** Moves a point of the canopy slightly below the fabric. */
	private static Vector3f inset(Vector3f point) {
		float radius = Mth.sqrt(point.x * point.x + point.z * point.z);
		float scale = Math.max(0.0F, 1.0F - RIB_INSET / radius);
		return new Vector3f(point.x * scale, point.y - RIB_INSET * 0.5F, point.z * scale);
	}

	private static void drawWater(Brush brush, Vector3f[][] canopy, Vector3f down, State state, Matrix4f toView) {
		Vector3f[] rim = canopy[RINGS];
		brush.color = WATER_COLOR;
		brush.fixedNormal = new Vector3f(0.0F, 1.0F, 0.0F);

		for (int i = 0; i < SPOKES * BEADS; i++) {
			int spoke = i / BEADS;
			boolean rib = i % (BEADS * 2) == 0;
			Vector3f anchor = new Vector3f(rim[spoke]).lerp(rim[(spoke + 1) % SPOKES], (float) (i % BEADS) / BEADS);

			if (state.firstPerson() && toView.transformPosition(anchor, new Vector3f()).z > -MIN_WATER_DISTANCE) {
				// Would cover too much of the view
				continue;
			}

			// Water runs down along the ribs, so they drip more often
			float period = (rib ? 0.9F : 2.2F) + random(i, 1) * (rib ? 0.7F : 2.6F);
			float time = state.seconds() / period + random(i, 2);
			int cycle = Mth.floor(time);
			float phase = time - cycle;

			if (random(i, cycle + 3) > state.wetness()) {
				continue;
			}

			float size = (rib ? 0.021F : 0.015F) * (0.8F + 0.4F * random(i, cycle + 4));
			float hangTime = 1.0F - 0.42F / period;

			if (phase < hangTime) {
				// Grows until it is too heavy
				float grown = Mth.sqrt(phase / hangTime);
				drop(brush, anchor, down, size * grown, size * grown * 1.3F);
			} else {
				float fall = (phase - hangTime) / (1.0F - hangTime);
				Vector3f position = new Vector3f(down).mul(FALL_DISTANCE * fall * fall).add(anchor);
				drop(brush, position, down, size * 0.8F, size * (1.4F + 2.0F * fall));
			}
		}
	}

	private static void drop(Brush brush, Vector3f top, Vector3f down, float halfWidth, float halfLength) {
		brush.beam(WATER, top, new Vector3f(down).mul(halfLength * 2.0F).add(top), halfWidth);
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
	public record State(int color, float openness, float wetness, float seconds, boolean firstPerson) {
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
