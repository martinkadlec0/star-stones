package net.harou.starstones.client.map;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import net.harou.starstones.StarStones;

/**
 * Our JourneyMap plugin, found by JourneyMap through the {@code journeymap} entrypoint (so only loaded with it).
 */
@JourneyMapPlugin(apiVersion = "2.0.0")
public class StarStonesJourneyMapPlugin implements IClientPlugin {

	@Override
	public String getModId() {
		return StarStones.ID;
	}

	@Override
	public void initialize(IClientAPI api) {
		JourneyMapWaypoints.INSTANCE.init(api);
		ClientEventRegistry.MAPPING_EVENT.subscribe(StarStones.ID, JourneyMapWaypoints.INSTANCE::onMapping);
	}

}
