package net.harou.starstones.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.harou.starstones.address.Address;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.StreamCodec;

/**
 * A Starstone a player knows about: its address and where it stands.
 */
public record KnownStone(Address address, GlobalPos pos) {

	public static final Codec<KnownStone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Address.CODEC.fieldOf("address")
			.forGetter(KnownStone::address),
		GlobalPos.CODEC.fieldOf("pos")
			.forGetter(KnownStone::pos))
		.apply(instance, KnownStone::new));
	public static final StreamCodec<ByteBuf, KnownStone> STREAM_CODEC = StreamCodec.composite(
		Address.STREAM_CODEC, KnownStone::address,
		GlobalPos.STREAM_CODEC, KnownStone::pos,
		KnownStone::new);

}
