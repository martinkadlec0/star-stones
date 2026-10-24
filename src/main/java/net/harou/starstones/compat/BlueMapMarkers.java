package net.harou.starstones.compat;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.BlueMapMap;
import de.bluecolored.bluemap.api.BlueMapWorld;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.harou.starstones.ModConfig;
import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.harou.starstones.address.StarstoneRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Where Starstones stand, as markers on BlueMap's web map. Without their addresses: the map is usually public, and
 * knowing an address is what lets you travel. Carried stones are left out. The markers follow the registry from the
 * server tick (BlueMap keeps marker sets thread safe), and are built again when BlueMap (re)loads, which forgets them.
 * Only loaded when BlueMap is installed.
 */
public class BlueMapMarkers {

	private static final String MARKER_SET = StarStones.ID;

	@Nullable
	private static volatile BlueMapAPI api;

	// What the markers were last built from
	@Nullable
	private static BlueMapAPI builtFor;
	@Nullable
	private static StarstoneRegistry builtFrom;
	private static int builtChanges;
	private static boolean builtEnabled;

	public static void init() {
		BlueMapAPI.onEnable(enabled -> api = enabled);
		BlueMapAPI.onDisable(disabled -> api = null);
		ServerTickEvents.END_SERVER_TICK.register(BlueMapMarkers::tick);
	}

	private static void tick(MinecraftServer server) {
		BlueMapAPI current = api;
		if (current == null)
			return;
		StarstoneRegistry registry = StarstoneRegistry.get(server);
		boolean enabled = ModConfig.get().blueMapMarkers;
		if (current == builtFor && registry == builtFrom && registry.changes() == builtChanges
			&& enabled == builtEnabled)
			return;
		builtFor = current;
		builtFrom = registry;
		builtChanges = registry.changes();
		builtEnabled = enabled;

		for (ServerLevel level : server.getAllLevels())
			current.getWorld(level)
				.map(BlueMapWorld::getMaps)
				.ifPresent(maps -> {
					MarkerSet markers = enabled ? markers(registry, level) : null;
					for (BlueMapMap map : maps)
						if (markers == null)
							map.getMarkerSets()
								.remove(MARKER_SET);
						else
							map.getMarkerSets()
								.put(MARKER_SET, markers);
				});
	}

	private static MarkerSet markers(StarstoneRegistry registry, ServerLevel level) {
		MarkerSet markers = MarkerSet.builder()
			.label("Starstones")
			.build();
		for (Map.Entry<Address, GlobalPos> stone : registry.stones()
			.entrySet()) {
			BlockPos pos = stone.getValue()
				.pos();
			if (stone.getValue()
				.dimension() != level.dimension() || registry.isCarried(stone.getKey()))
				continue;
			// Named by position: marker ids are public too
			markers.getMarkers()
				.put(pos.getX() + "_" + pos.getY() + "_" + pos.getZ(), POIMarker.builder()
					.label("Starstone")
					.position(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5)
					.build());
		}
		return markers;
	}

}
