package net.harou.starstones.registry;

import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.harou.starstones.StarStones;
import net.harou.starstones.item.BlankScrollItem;
import net.harou.starstones.item.StarScrollItem;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class ModItems {

	public static final BlockItem STARSTONE = registerBlockItem("starstone", ModBlocks.STARSTONE);

	public static final BlankScrollItem BLANK_SCROLL =
		register("blank_scroll", BlankScrollItem::new, new Item.Properties());

	public static final StarScrollItem STAR_SCROLL =
		register("star_scroll", StarScrollItem::new, new Item.Properties().stacksTo(16)
			.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));

	private static <T extends Item> T register(String name, Function<Item.Properties, T> factory,
		Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, StarStones.asResource(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static BlockItem registerBlockItem(String name, Block block) {
		return register(name, properties -> new BlockItem(block, properties), new Item.Properties()
			.useBlockDescriptionPrefix());
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
			.register(entries -> entries.accept(STARSTONE));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
			.register(entries -> entries.accept(BLANK_SCROLL));
	}

}
