package net.harou.starstones.network;

import java.util.List;

import io.netty.buffer.ByteBuf;
import net.harou.starstones.StarStones;
import net.harou.starstones.map.KnownStone;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client, on join: all Starstones the player knows.
 */
public record KnownStonesPacket(List<KnownStone> stones) implements CustomPacketPayload {

	public static final Type<KnownStonesPacket> TYPE = new Type<>(StarStones.asResource("known_stones"));
	public static final StreamCodec<ByteBuf, KnownStonesPacket> STREAM_CODEC = KnownStone.STREAM_CODEC
		.apply(ByteBufCodecs.list())
		.map(KnownStonesPacket::new, KnownStonesPacket::stones);

	@Override
	public Type<KnownStonesPacket> type() {
		return TYPE;
	}

}
