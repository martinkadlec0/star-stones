package net.harou.starstones;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.harou.starstones.block.StaleStones;
import net.harou.starstones.command.StarstonesCommand;
import net.harou.starstones.compat.BlueMapMarkers;
import net.harou.starstones.compat.CarryOnSupport;
import net.harou.starstones.map.KnownStones;
import net.harou.starstones.network.ModPackets;
import net.harou.starstones.registry.ModBlockEntities;
import net.harou.starstones.registry.ModBlocks;
import net.harou.starstones.registry.ModDataComponents;
import net.harou.starstones.registry.ModItems;
import net.harou.starstones.registry.ModStats;
import net.harou.starstones.travel.StarTravel;
import net.minecraft.resources.Identifier;

public class StarStones implements ModInitializer {

	public static final String ID = "star_stones";
	public static final Logger LOGGER = LoggerFactory.getLogger(ID);

	public static Identifier asResource(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		ModDataComponents.init();
		ModBlocks.init();
		ModBlockEntities.init();
		ModItems.init();
		ModPackets.init();
		ModStats.init();
		KnownStones.init();
		StaleStones.init();
		if (FabricLoader.getInstance()
			.isModLoaded("carryon"))
			CarryOnSupport.init();
		if (FabricLoader.getInstance()
			.isModLoaded("bluemap"))
			BlueMapMarkers.init();
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> KnownStones.onJoin(listener.player));
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> StarstonesCommand
			.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> ModConfig.load());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> StarTravel.clearPending());
		// Getting hurt interrupts reading a scroll, so it can't be used to escape a fight
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
			if (damage > 0 && entity.getUseItem()
				.is(ModItems.STAR_SCROLL))
				entity.stopUsingItem();
		});
	}

}
