package net.harou.starstones.client.map;

import java.util.Collection;

import org.jetbrains.annotations.Nullable;

import net.harou.starstones.ModConfig;
import net.harou.starstones.StarStones;
import net.harou.starstones.map.KnownStone;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;
import xaero.hud.minimap.waypoint.thirdparty.ThirdPartyWaypoints;
import xaero.hud.minimap.world.container.MinimapWorldContainer;
import xaero.hud.minimap.world.container.MinimapWorldRootContainer;

/**
 * Known Starstones as third-party waypoints in Xaero's Minimap (Xaero's World Map shows them too). Only loaded when
 * Xaero's Minimap is installed. The client option hides them without removing them.
 */
public class XaeroWaypoints implements MapWaypoints {

	private static final Identifier ORIGIN = StarStones.asResource("starstones");

	@Nullable
	private MinimapSession filledSession;

	@Override
	public void tick(Collection<KnownStone> stones) {
		MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
		if (session != null && session != filledSession)
			resync(stones);
	}

	@Override
	public void resync(Collection<KnownStone> stones) {
		MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
		filledSession = session;
		if (session == null)
			return;
		MinimapWorldRootContainer root = session.getWorldManager()
			.getAutoRootContainer();
		for (MinimapWorldContainer container : root.getSubContainers())
			container.getThirdPartyWaypointManager()
				.clearOrigin(ORIGIN);
		stones.forEach(this::add);
	}

	@Override
	public void add(KnownStone stone) {
		ThirdPartyWaypoints waypoints = waypoints(stone);
		if (waypoints == null)
			return;
		// Xaero draws names in the normal font, so the address is in Latin letters here
		String address = stone.address()
			.latin();
		BlockPos pos = stone.pos()
			.pos();
		// On top of the stone (it is two blocks tall), so Xaero's teleport to waypoint doesn't land inside it
		waypoints.add(address, new Waypoint(pos.getX(), pos.getY() + 2, pos.getZ(), "Starstone " + address, "S",
			WaypointColor.AQUA, WaypointPurpose.NORMAL));
	}

	@Override
	public void remove(KnownStone stone) {
		ThirdPartyWaypoints waypoints = waypoints(stone);
		if (waypoints != null)
			waypoints.remove(stone.address()
				.latin());
	}

	/**
	 * Our waypoints in the container of the stone's dimension.
	 */
	@Nullable
	private static ThirdPartyWaypoints waypoints(KnownStone stone) {
		MinimapSession session = BuiltInHudModules.MINIMAP.getCurrentSession();
		if (session == null)
			return null;
		MinimapWorldRootContainer root = session.getWorldManager()
			.getAutoRootContainer();
		String dimension = session.getDimensionHelper()
			.getDimensionDirectoryName(stone.pos()
				.dimension());
		ThirdPartyWaypoints waypoints = root.addSubContainer(root.getPath()
				.resolve(dimension))
			.getThirdPartyWaypointManager()
			.get(ORIGIN);
		if (!waypoints.hasEnabledStateGetter())
			waypoints.setEnabledStateGetter(() -> ModConfig.get().mapWaypoints);
		return waypoints;
	}

}
