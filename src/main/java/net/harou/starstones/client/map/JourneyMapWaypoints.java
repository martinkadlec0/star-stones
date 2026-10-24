package net.harou.starstones.client.map;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.event.MappingEvent;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import net.harou.starstones.ModConfig;
import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.harou.starstones.map.KnownStone;
import net.minecraft.core.BlockPos;

/**
 * Known Starstones as JourneyMap waypoints, through its plugin API (see {@link StarStonesJourneyMapPlugin}). Only loaded
 * when JourneyMap is installed. The waypoints are not saved with JourneyMap's own: they are added again whenever
 * JourneyMap starts mapping (a world or another dimension). The client option removes and adds them.
 */
public class JourneyMapWaypoints implements MapWaypoints {

	public static final JourneyMapWaypoints INSTANCE = new JourneyMapWaypoints();
	private static final int COLOR = 0x55FFFF;

	@Nullable
	private IClientAPI api;
	private boolean mapping;
	private boolean filled;
	// Whether the waypoints are shown (the client option when they were filled)
	private boolean shown;
	private final Map<Address, Waypoint> waypoints = new HashMap<>();

	private JourneyMapWaypoints() {
	}

	void init(IClientAPI api) {
		this.api = api;
	}

	void onMapping(MappingEvent event) {
		mapping = event.getStage() == MappingEvent.Stage.MAPPING_STARTED;
		filled = false;
		waypoints.clear();
	}

	@Override
	public void tick(Collection<KnownStone> stones) {
		if (api != null && mapping && (!filled || shown != ModConfig.get().mapWaypoints))
			resync(stones);
	}

	@Override
	public void resync(Collection<KnownStone> stones) {
		if (api == null || !mapping)
			return;
		api.removeAllWaypoints(StarStones.ID);
		waypoints.clear();
		filled = true;
		shown = ModConfig.get().mapWaypoints;
		if (shown)
			stones.forEach(this::add);
	}

	@Override
	public void add(KnownStone stone) {
		if (api == null || !filled || !shown)
			return;
		remove(stone);
		// JourneyMap draws names in the normal font, so the address is in Latin letters here
		BlockPos pos = stone.pos()
			.pos();
		// On top of the stone (it is two blocks tall), so teleporting to the waypoint doesn't land inside it
		Waypoint waypoint = WaypointFactory.createWaypoint(StarStones.ID, pos.above(2), "Starstone " + stone.address()
			.latin(),
			stone.pos()
				.dimension(),
			false);
		waypoint.setColor(COLOR);
		api.addWaypoint(StarStones.ID, waypoint);
		waypoints.put(stone.address(), waypoint);
	}

	@Override
	public void remove(KnownStone stone) {
		Waypoint waypoint = waypoints.remove(stone.address());
		if (api != null && waypoint != null)
			api.removeWaypoint(StarStones.ID, waypoint);
	}

}
