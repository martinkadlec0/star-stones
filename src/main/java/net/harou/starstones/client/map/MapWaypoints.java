package net.harou.starstones.client.map;

import java.util.Collection;

import net.harou.starstones.map.KnownStone;

/**
 * Known stones as waypoints in a map mod.
 */
public interface MapWaypoints {

	/**
	 * Called every client tick, to fill the map again when it needs it (e.g. a new map session).
	 */
	void tick(Collection<KnownStone> stones);

	/**
	 * Replaces all our waypoints.
	 */
	void resync(Collection<KnownStone> stones);

	void add(KnownStone stone);

	void remove(KnownStone stone);

}
