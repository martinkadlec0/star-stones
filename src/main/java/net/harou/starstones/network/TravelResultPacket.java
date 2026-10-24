package net.harou.starstones.network;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.StarStones;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: whether the jump worked, and if not, why.
 */
public record TravelResultPacket(boolean success, Optional<Component> message) implements CustomPacketPayload {

	public static final Type<TravelResultPacket> TYPE = new Type<>(StarStones.asResource("travel_result"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TravelResultPacket> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, TravelResultPacket::success,
		ComponentSerialization.OPTIONAL_STREAM_CODEC, TravelResultPacket::message,
		TravelResultPacket::new);

	public TravelResultPacket(boolean success, @Nullable Component message) {
		this(success, Optional.ofNullable(message));
	}

	@Override
	public Type<TravelResultPacket> type() {
		return TYPE;
	}

}
