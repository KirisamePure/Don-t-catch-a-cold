package io.github.kirisamepure.dontcatchacold.client.umbrella;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

public enum UmbrellaStyle implements StringRepresentable {
	SOLID("solid"),
	/** See-through canopy. */
	TRANSPARENT("transparent"),
	/** Ignores the color of the model, every panel has its own. */
	RAINBOW("rainbow");

	public static final Codec<UmbrellaStyle> CODEC = StringRepresentable.fromEnum(UmbrellaStyle::values);

	private final String name;

	UmbrellaStyle(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}
}
