package net.harou.starstones.client.map;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.loader.api.FabricLoader;
import net.harou.starstones.address.Address;
import net.harou.starstones.map.KnownStone;

/**
 * The Starstones this player knows, as the server sent them. Passed on to Xaero's Minimap as waypoints when it is
 * installed.
 */
public class ClientKnownStones {

	private static final boolean XAERO = FabricLoader.getInstance()
		.isModLoaded("xaerominimap");
	private static final Map<Address, KnownStone> STONES = new HashMap<>();

	public static void replaceAll(Iterable<KnownStone> stones) {
		STONES.clear();
		stones.forEach(stone -> STONES.put(stone.address(), stone));
		if (XAERO)
			XaeroWaypoints.resync(STONES.values());
	}

	public static void add(KnownStone stone) {
		KnownStone previous = STONES.put(stone.address(), stone);
		if (XAERO && !stone.equals(previous)) {
			if (previous != null)
				XaeroWaypoints.remove(previous);
			XaeroWaypoints.add(stone);
		}
	}

	public static void remove(KnownStone stone) {
		if (STONES.remove(stone.address(), stone) && XAERO)
			XaeroWaypoints.remove(stone);
	}

	public static void clear() {
		STONES.clear();
	}

	// Xaero's map session can start after the list arrived (or restart): fill it again then
	public static void tick() {
		if (XAERO)
			XaeroWaypoints.tick(STONES.values());
	}

}
