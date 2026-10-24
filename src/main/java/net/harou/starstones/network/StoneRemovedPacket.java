package net.harou.starstones.network;

import io.netty.buffer.ByteBuf;
import net.harou.starstones.StarStones;
import net.harou.starstones.map.KnownStone;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: a Starstone was destroyed.
 */
public record StoneRemovedPacket(KnownStone stone) implements CustomPacketPayload {

	public static final Type<StoneRemovedPacket> TYPE = new Type<>(StarStones.asResource("stone_removed"));
	public static final StreamCodec<ByteBuf, StoneRemovedPacket> STREAM_CODEC = KnownStone.STREAM_CODEC
		.map(StoneRemovedPacket::new, StoneRemovedPacket::stone);

	@Override
	public Type<StoneRemovedPacket> type() {
		return TYPE;
	}

}
