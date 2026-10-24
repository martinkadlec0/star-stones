package net.harou.starstones.client.compat;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.address.Address;
import net.harou.starstones.client.StarstoneItemModel;
import net.harou.starstones.registry.ModBlocks;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import tschipp.carryon.common.carry.CarryOnData;
import tschipp.carryon.common.carry.CarryOnDataManager;

/**
 * Shows the address on a Starstone a player carries with Carry On, read from the stone's data Carry On keeps. Carry On
 * draws the carried block without telling the item model who carries it, so {@code CarriedObjectRenderMixin} remembers
 * the player while Carry On draws. Only loaded when Carry On is installed.
 */
public class CarryOnClientSupport {

	@Nullable
	private static Player drawing;

	public static void init() {
		StarstoneItemModel.carriedAddress = () -> drawing == null ? null : carriedAddress(drawing);
	}

	public static void setDrawing(@Nullable Player player) {
		drawing = player;
	}

	private static @Nullable Address carriedAddress(Player player) {
		CarryOnData carry = CarryOnDataManager.getCarryData(player);
		if (!carry.isCarrying(CarryOnData.CarryType.BLOCK) || !carry.getBlock()
			.is(ModBlocks.STARSTONE))
			return null;
		// The stone's saved data, as Carry On keeps it
		Tag address = carry.getNbt()
			.getCompoundOrEmpty("tile")
			.get("address");
		return address == null ? null
			: Address.CODEC.parse(NbtOps.INSTANCE, address)
				.result()
				.orElse(null);
	}

}
