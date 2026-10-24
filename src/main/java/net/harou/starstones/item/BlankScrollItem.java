package net.harou.starstones.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Turned into a {@link StarScrollItem} by using it on a Starstone (see the Starstone block).
 */
public class BlankScrollItem extends Item {

	public BlankScrollItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack itemStack, TooltipContext context, TooltipDisplay display,
		Consumer<Component> builder, TooltipFlag tooltipFlag) {
		builder.accept(Component.translatable("item.star_stones.blank_scroll.tooltip")
			.withStyle(ChatFormatting.GRAY));
	}

}
