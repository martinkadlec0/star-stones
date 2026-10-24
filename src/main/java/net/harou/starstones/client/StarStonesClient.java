package net.harou.starstones.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.harou.starstones.network.OpenTravelScreenPacket;
import net.harou.starstones.network.TravelResultPacket;
import net.harou.starstones.registry.ModBlockEntities;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public class StarStonesClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		BlockEntityRenderers.register(ModBlockEntities.STARSTONE, StarstoneRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(OpenTravelScreenPacket.TYPE, (packet, context) -> context.client().gui
			.setScreen(new TravelScreen(packet.stone(), packet.address())));
		ClientPlayNetworking.registerGlobalReceiver(TravelResultPacket.TYPE, (packet, context) -> {
			if (context.client().gui.screen() instanceof TravelScreen screen)
				screen.onResult(packet);
		});
	}

}
