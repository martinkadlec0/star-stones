package net.harou.starstones.client.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.loader.api.FabricLoader;
import net.harou.starstones.address.Address;
import net.harou.starstones.map.KnownStone;

/**
 * The Starstones this player knows, as the server sent them. Passed on as waypoints to the map mods that are installed
 * (Xaero's Minimap, JourneyMap).
 */
public class ClientKnownStones {

	private static final Map<Address, KnownStone> STONES = new HashMap<>();
	private static final List<MapWaypoints> MAPS = maps();

	// The map mod classes are only loaded when the mod is installed
	private static List<MapWaypoints> maps() {
		FabricLoader loader = FabricLoader.getInstance();
		List<MapWaypoints> maps = new ArrayList<>();
		if (loader.isModLoaded("xaerominimap"))
			maps.add(new XaeroWaypoints());
		if (loader.isModLoaded("journeymap"))
			maps.add(JourneyMapWaypoints.INSTANCE);
		return maps;
	}

	public static void replaceAll(Iterable<KnownStone> stones) {
		STONES.clear();
		stones.forEach(stone -> STONES.put(stone.address(), stone));
		MAPS.forEach(map -> map.resync(STONES.values()));
	}

	public static void add(KnownStone stone) {
		KnownStone previous = STONES.put(stone.address(), stone);
		if (stone.equals(previous))
			return;
		for (MapWaypoints map : MAPS) {
			if (previous != null)
				map.remove(previous);
			map.add(stone);
		}
	}

	public static void remove(KnownStone stone) {
		if (STONES.remove(stone.address(), stone))
			MAPS.forEach(map -> map.remove(stone));
	}

	public static void clear() {
		STONES.clear();
	}

	// A map session can start after the list arrived (or restart): the maps fill it again then
	public static void tick() {
		MAPS.forEach(map -> map.tick(STONES.values()));
	}

}
