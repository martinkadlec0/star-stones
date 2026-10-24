package net.harou.starstones.network;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.harou.starstones.block.StarstoneBlockEntity;
import net.harou.starstones.registry.ModStats;
import net.harou.starstones.travel.StarTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client to server: the player entered an address at the Starstone at that position and pressed the button.
 */
public record TravelPacket(BlockPos stone, Address address) implements CustomPacketPayload {

	public static final Type<TravelPacket> TYPE = new Type<>(StarStones.asResource("travel"));
	public static final StreamCodec<ByteBuf, TravelPacket> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC, TravelPacket::stone,
		Address.STREAM_CODEC, TravelPacket::address,
		TravelPacket::new);

	// The screen stays open while the player moves, so allow a few blocks more than reach
	public void handle(ServerPlayer player) {
		// Always answer, the screen waits for it
		if (!player.isAlive() || !player.isWithinBlockInteractionRange(stone, 4)
			|| !(player.level()
				.getBlockEntity(stone) instanceof StarstoneBlockEntity from)) {
			answer(player, new StarTravel.Failure.Interrupted());
			return;
		}
		StarTravel.fromStone(player, from, address)
			.thenAccept(failure -> {
				if (failure == null)
					player.awardStat(ModStats.STARSTONE_JUMPS);
				answer(player, failure);
			});
	}

	private static void answer(ServerPlayer player, StarTravel.Failure failure) {
		// A wrong address explains itself (the fail sound, the address cleared); other reasons are shown
		boolean explain = failure != null && !(failure instanceof StarTravel.Failure.UnknownAddress);
		ServerPlayNetworking.send(player, new TravelResultPacket(failure == null, explain ? failure.message() : null));
	}

	@Override
	public Type<TravelPacket> type() {
		return TYPE;
	}

}
