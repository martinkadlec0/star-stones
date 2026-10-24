package net.harou.starstones.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class ModPackets {

	public static void init() {
		PayloadTypeRegistry.serverboundPlay()
			.register(TravelPacket.TYPE, TravelPacket.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TravelPacket.TYPE, (packet, context) -> packet.handle(context.player()));

		PayloadTypeRegistry.clientboundPlay()
			.register(OpenTravelScreenPacket.TYPE, OpenTravelScreenPacket.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay()
			.register(TravelResultPacket.TYPE, TravelResultPacket.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay()
			.register(KnownStonesPacket.TYPE, KnownStonesPacket.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay()
			.register(StoneDiscoveredPacket.TYPE, StoneDiscoveredPacket.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay()
			.register(StoneRemovedPacket.TYPE, StoneRemovedPacket.STREAM_CODEC);
	}

}
