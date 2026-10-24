package net.harou.starstones.network;

import io.netty.buffer.ByteBuf;
import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: open the travel screen of the Starstone at that position.
 */
public record OpenTravelScreenPacket(BlockPos stone, Address address) implements CustomPacketPayload {

	public static final Type<OpenTravelScreenPacket> TYPE = new Type<>(StarStones.asResource("open_travel_screen"));
	public static final StreamCodec<ByteBuf, OpenTravelScreenPacket> STREAM_CODEC = StreamCodec.composite(
		BlockPos.STREAM_CODEC, OpenTravelScreenPacket::stone,
		Address.STREAM_CODEC, OpenTravelScreenPacket::address,
		OpenTravelScreenPacket::new);

	@Override
	public Type<OpenTravelScreenPacket> type() {
		return TYPE;
	}

}
