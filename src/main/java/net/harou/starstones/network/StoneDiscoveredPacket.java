package net.harou.starstones.network;

import io.netty.buffer.ByteBuf;
import net.harou.starstones.StarStones;
import net.harou.starstones.map.KnownStone;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the player got to know a Starstone (placed, used or arrived at it).
 */
public record StoneDiscoveredPacket(KnownStone stone) implements CustomPacketPayload {

	public static final Type<StoneDiscoveredPacket> TYPE = new Type<>(StarStones.asResource("stone_discovered"));
	public static final StreamCodec<ByteBuf, StoneDiscoveredPacket> STREAM_CODEC = KnownStone.STREAM_CODEC
		.map(StoneDiscoveredPacket::new, StoneDiscoveredPacket::stone);

	@Override
	public Type<StoneDiscoveredPacket> type() {
		return TYPE;
	}

}
