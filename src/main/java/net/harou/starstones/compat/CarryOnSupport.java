package net.harou.starstones.compat;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.harou.starstones.StarStones;
import net.harou.starstones.block.StarstoneBlock;
import net.harou.starstones.block.StarstoneHalf;
import net.harou.starstones.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import tschipp.carryon.common.carry.CarryOnDataManager;
import tschipp.carryon.common.carry.PickupHandler;

/**
 * Carry On can pick up a Starstone and place it elsewhere; it keeps its address (see StarstoneBlockEntity). Carry On
 * picks up the clicked block, so a click on the upper half picks up the lower one, which holds the stone's data. Only
 * loaded when Carry On is installed.
 */
public class CarryOnSupport {

	private static final Identifier BEFORE_CARRY_ON = StarStones.asResource("before_carry_on");

	public static void init() {
		UseBlockCallback.EVENT.addPhaseOrdering(BEFORE_CARRY_ON, Event.DEFAULT_PHASE);
		UseBlockCallback.EVENT.register(BEFORE_CARRY_ON, (player, level, hand, hit) -> {
			BlockPos pos = hit.getBlockPos();
			BlockState state = level.getBlockState(pos);
			if (level.isClientSide() || !state.is(ModBlocks.STARSTONE)
				|| state.getValue(StarstoneBlock.HALF) != StarstoneHalf.UPPER || CarryOnDataManager.getCarryData(player)
					.isCarrying())
				return InteractionResult.PASS;
			boolean pickedUp = PickupHandler.tryPickUpBlock((ServerPlayer) player, pos.below(), level,
				(lowerState, lowerPos) -> PlayerBlockBreakEvents.BEFORE.invoker()
					.beforeBlockBreak(level, player, lowerPos, lowerState, level.getBlockEntity(lowerPos)));
			return pickedUp ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
	}

}
