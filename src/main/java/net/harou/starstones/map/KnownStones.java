package net.harou.starstones.map;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.harou.starstones.StarStones;
import net.harou.starstones.address.StarstoneRegistry;
import net.harou.starstones.network.KnownStonesPacket;
import net.harou.starstones.network.StoneDiscoveredPacket;
import net.harou.starstones.network.StoneRemovedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Starstones each player knows (placed, used or arrived at), kept with the player. Clients get the list on join and
 * every change, to show the stones on a map (see the Xaero's Minimap support).
 */
public class KnownStones {

	public static final AttachmentType<List<KnownStone>> KNOWN = AttachmentRegistry.create(
		StarStones.asResource("known_starstones"), builder -> builder.persistent(KnownStone.CODEC.listOf())
			.copyOnDeath());

	public static void init() {
	}

	public static void discover(ServerPlayer player, KnownStone stone) {
		List<KnownStone> known = player.getAttachedOrElse(KNOWN, List.of());
		if (!known.contains(stone)) {
			// The address moved to another stone, or the stone got a new address
			List<KnownStone> updated = new ArrayList<>(known);
			updated.removeIf(other -> other.address()
				.equals(stone.address()) || other.pos()
					.equals(stone.pos()));
			updated.add(stone);
			player.setAttached(KNOWN, List.copyOf(updated));
		}
		ServerPlayNetworking.send(player, new StoneDiscoveredPacket(stone));
	}

	/**
	 * Sends the player the stones they know that still stand, forgetting the ones that are gone.
	 */
	public static void onJoin(ServerPlayer player) {
		StarstoneRegistry registry = StarstoneRegistry.get(player.level()
			.getServer());
		List<KnownStone> known = player.getAttachedOrElse(KNOWN, List.of());
		List<KnownStone> standing = known.stream()
			.filter(stone -> stone.pos()
				.equals(registry.find(stone.address())))
			.toList();
		if (standing.size() != known.size())
			player.setAttached(KNOWN, standing);
		ServerPlayNetworking.send(player, new KnownStonesPacket(standing));
	}

	/**
	 * A stone was destroyed: everyone online forgets it (players who are offline do on their next join).
	 */
	public static void removed(MinecraftServer server, KnownStone stone) {
		for (ServerPlayer player : server.getPlayerList()
			.getPlayers()) {
			List<KnownStone> known = player.getAttachedOrElse(KNOWN, List.of());
			if (known.contains(stone))
				player.setAttached(KNOWN, known.stream()
					.filter(other -> !other.equals(stone))
					.toList());
			ServerPlayNetworking.send(player, new StoneRemovedPacket(stone));
		}
	}

}
