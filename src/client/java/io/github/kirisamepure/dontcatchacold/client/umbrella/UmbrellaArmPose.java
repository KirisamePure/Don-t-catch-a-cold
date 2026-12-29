package io.github.kirisamepure.dontcatchacold.client.umbrella;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Holds the arm with the umbrella up. The values are how far each arm is raised, from 0 to 1. */
public final class UmbrellaArmPose {
	public static final RenderStateDataKey<Float> LEFT = RenderStateDataKey.create(() -> "Don't Catch a Cold: left umbrella arm");
	public static final RenderStateDataKey<Float> RIGHT = RenderStateDataKey.create(() -> "Don't Catch a Cold: right umbrella arm");

	private static final float X_ROT = -65.0F * Mth.DEG_TO_RAD;
	private static final float Y_ROT = -12.0F * Mth.DEG_TO_RAD;
	/** Vanilla lowers the arms by this much while sneaking. */
	private static final float CROUCH_X_ROT = 0.4F;

	private UmbrellaArmPose() {
	}

	public static void apply(ModelPart arm, float raised, boolean right, boolean crouching) {
		arm.xRot = Mth.lerp(raised, arm.xRot, crouching ? X_ROT - CROUCH_X_ROT : X_ROT);
		arm.yRot = Mth.lerp(raised, arm.yRot, right ? Y_ROT : -Y_ROT);
		arm.zRot = Mth.lerp(raised, arm.zRot, 0.0F);
	}
}
