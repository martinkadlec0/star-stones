package net.harou.starstones.block;

import net.minecraft.util.StringRepresentable;

/**
 * The two halves of a Starstone. Our own type instead of the vanilla DoubleBlockHalf: Carry On refuses any block with a
 * property of that type (doors, tall plants).
 */
public enum StarstoneHalf implements StringRepresentable {
	LOWER("lower"),
	UPPER("upper");

	private final String name;

	StarstoneHalf(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
