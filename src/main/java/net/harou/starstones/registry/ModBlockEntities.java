package net.harou.starstones.registry;

import java.util.Set;

import net.harou.starstones.StarStones;
import net.harou.starstones.block.StarstoneBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class ModBlockEntities {

	public static final BlockEntityType<StarstoneBlockEntity> STARSTONE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, StarStones.asResource("starstone"),
		new BlockEntityType<>(StarstoneBlockEntity::new, Set.of(ModBlocks.STARSTONE)));

	public static void init() {
	}

}
