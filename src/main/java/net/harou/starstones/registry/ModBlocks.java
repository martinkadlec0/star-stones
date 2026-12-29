package net.harou.starstones.registry;

import java.util.function.Function;

import net.harou.starstones.StarStones;
import net.harou.starstones.block.StarstoneBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public class ModBlocks {

	public static final StarstoneBlock STARSTONE = register("starstone", StarstoneBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.DEEPSLATE)
		.strength(5, 1200)
		.requiresCorrectToolForDrops()
		.sound(BlockSoundSets.POLISHED_DEEPSLATE)
		.lightLevel(state -> 7)
		.pushReaction(PushReaction.IMMOVEABLE));

	private static <T extends Block> T register(String name, Function<BlockBehaviour.Properties, T> factory,
		BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, StarStones.asResource(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	public static void init() {
	}

}
