package net.harou.starstones.registry;

import net.harou.starstones.StarStones;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.StatFormatter;
import net.minecraft.stats.Stats;

/**
 * Statistics shown in the vanilla statistics screen.
 */
public class ModStats {

	/** Jumps from a Starstone */
	public static final Identifier STARSTONE_JUMPS = register("starstone_jumps");
	/** Jumps by reading a Star Scroll */
	public static final Identifier SCROLL_JUMPS = register("scroll_jumps");

	private static Identifier register(String name) {
		Identifier id = StarStones.asResource(name);
		Registry.register(BuiltInRegistries.CUSTOM_STAT, id, id);
		Stats.CUSTOM.get(id, StatFormatter.DEFAULT);
		return id;
	}

	public static void init() {
	}

}
