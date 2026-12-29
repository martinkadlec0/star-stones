package net.harou.starstones.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.harou.starstones.ModConfig;
import net.harou.starstones.client.compat.CarryOnClientSupport;
import net.harou.starstones.client.map.ClientKnownStones;
import net.harou.starstones.item.StarScrollItem;
import net.harou.starstones.network.KnownStonesPacket;
import net.harou.starstones.network.OpenTravelScreenPacket;
import net.harou.starstones.network.StoneDiscoveredPacket;
import net.harou.starstones.network.StoneRemovedPacket;
import net.harou.starstones.network.TravelResultPacket;
import net.harou.starstones.registry.ModBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.WritableRegistry;

public class StarStonesClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		ModConfig.load();
		BlockEntityRenderers.register(
			(WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
			ModBlockEntities.STARSTONE, StarstoneRenderer::new);
		StarstoneItemModel.register();
		StarScrollItem.showLatin = () -> Minecraft.getInstance()
			.hasShiftDown();
		if (FabricLoader.getInstance()
			.isModLoaded("carryon"))
			CarryOnClientSupport.init();

		ClientPlayNetworking.registerGlobalReceiver(OpenTravelScreenPacket.TYPE, (packet, context) -> context.client().gui
			.setScreen(new TravelScreen(packet.stone(), packet.address())));
		ClientPlayNetworking.registerGlobalReceiver(TravelResultPacket.TYPE, (packet, context) -> {
			if (context.client().gui.screen() instanceof TravelScreen screen)
				screen.onResult(packet);
		});

		// Known stones, shown on Xaero's maps when installed
		ClientPlayNetworking.registerGlobalReceiver(KnownStonesPacket.TYPE,
			(packet, context) -> ClientKnownStones.replaceAll(packet.stones()));
		ClientPlayNetworking.registerGlobalReceiver(StoneDiscoveredPacket.TYPE,
			(packet, context) -> ClientKnownStones.add(packet.stone()));
		ClientPlayNetworking.registerGlobalReceiver(StoneRemovedPacket.TYPE,
			(packet, context) -> ClientKnownStones.remove(packet.stone()));
		ClientTickEvents.END_CLIENT_TICK.register(client -> ClientKnownStones.tick());
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> ClientKnownStones.clear());
	}

}
