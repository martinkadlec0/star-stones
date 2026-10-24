package net.harou.starstones.item;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.harou.starstones.address.Address;
import net.harou.starstones.registry.ModDataComponents;
import net.harou.starstones.registry.ModStats;
import net.harou.starstones.travel.StarTravel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A scroll inscribed with the address of a Starstone. Reading it (holding use) teleports to that stone and uses it up;
 * if the stone is gone, it is used up as well.
 * Getting hurt while reading stops it (see StarStones).
 */
public class StarScrollItem extends Item {

	private static final int USE_TICKS = 32;

	/** Whether the tooltip shows the address in Latin letters (while Shift is held); set by the client */
	public static BooleanSupplier showLatin = () -> false;

	public StarScrollItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player.getItemInHand(hand)
			.get(ModDataComponents.ADDRESS) == null)
			return InteractionResult.PASS;
		level.playSound(player, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, .8f, 1.2f);
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack itemStack, LivingEntity user) {
		return USE_TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack itemStack) {
		return ItemUseAnimation.BOW;
	}

	// Glyph sparks gather around the reader, more the longer they read
	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack itemStack, int ticksRemaining) {
		if (!level.isClientSide() || ticksRemaining % 2 != 0)
			return;
		RandomSource random = entity.getRandom();
		float progress = 1 - ticksRemaining / (float) USE_TICKS;
		for (int i = 0; i < 2 + progress * 10; i++) {
			double angle = random.nextDouble() * Math.PI * 2, radius = 1.2 + random.nextDouble();
			// Enchant particles fly from position + speed to the position
			level.addParticle(ParticleTypes.ENCHANT, entity.getX(), entity.getY() + 1, entity.getZ(), Math.cos(angle) * radius,
				random.nextDouble() * 2 - 1, Math.sin(angle) * radius);
		}
		if (progress > .6f)
			level.addParticle(ParticleTypes.END_ROD, entity.getX() + (random.nextDouble() - .5),
				entity.getY() + random.nextDouble() * 2, entity.getZ() + (random.nextDouble() - .5), 0, .02, 0);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack itemStack, Level level, LivingEntity entity) {
		Address address = itemStack.get(ModDataComponents.ADDRESS);
		if (address == null || !(entity instanceof ServerPlayer player))
			return itemStack;

		// The destination loads first: the scroll is used up only if it's still in hand when the jump happens
		InteractionHand hand = player.getUsedItemHand();
		ItemStack read = itemStack.copy();
		StarTravel.withScroll(player, address, () -> ItemStack.isSameItemSameComponents(player.getItemInHand(hand), read) ? null
			: new StarTravel.Failure.Interrupted())
			.thenAccept(failure -> {
				// Used up when it worked, and also when its stone is gone: then it fizzles without a word
				boolean stoneGone = failure instanceof StarTravel.Failure.UnknownAddress;
				if (failure == null || stoneGone)
					player.getItemInHand(hand)
						.consume(1, player);
				if (failure == null) {
					player.awardStat(ModStats.SCROLL_JUMPS);
					return;
				}
				if (!stoneGone)
					player.sendOverlayMessage(failure.message()
						.copy()
						.withStyle(ChatFormatting.RED));
				player.level()
					.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS,
						1, 1);
			});
		return itemStack;
	}

	@Override
	public void appendHoverText(ItemStack itemStack, TooltipContext context, TooltipDisplay display,
		Consumer<Component> builder, TooltipFlag tooltipFlag) {
		Address address = itemStack.get(ModDataComponents.ADDRESS);
		if (address == null)
			return;
		builder.accept((showLatin.getAsBoolean() ? Component.literal(address.latin()) : address.spacedGlyphs())
			.withColor(Address.GLYPH_COLOR));
	}

}
