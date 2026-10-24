package net.harou.starstones.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.harou.starstones.address.Address;
import net.harou.starstones.address.StarstoneRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Forgets registered stones that are not there anymore, found in loaded chunks every ten seconds. Removing a stone
 * frees its address by itself; this catches what slips past that, like stones lost to a crash, deleted region files or
 * editing tools.
 */
public class StaleStones {

	private static final int INTERVAL = 200;

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(StaleStones::tick);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % INTERVAL != 0)
			return;
		StarstoneRegistry registry = StarstoneRegistry.get(server);
		List<Map.Entry<Address, GlobalPos>> stale = new ArrayList<>();
		for (Map.Entry<Address, GlobalPos> stone : registry.stones()
			.entrySet())
			if (!registry.isCarried(stone.getKey()) && isGone(server, stone.getKey(), stone.getValue()))
				stale.add(stone);
		stale.forEach(stone -> StarstoneBlockEntity.forgetStale(server, stone.getKey(), stone.getValue()));
	}

	// Only in a loaded chunk, which has its block entities
	private static boolean isGone(MinecraftServer server, Address address, GlobalPos pos) {
		ServerLevel level = server.getLevel(pos.dimension());
		if (level == null)
			return false;
		BlockPos blockPos = pos.pos();
		LevelChunk chunk = level.getChunkSource()
			.getChunkNow(SectionPos.blockToSectionCoord(blockPos.getX()), SectionPos.blockToSectionCoord(blockPos.getZ()));
		return chunk != null && !(chunk.getBlockEntity(blockPos,
			LevelChunk.EntityCreationType.CHECK) instanceof StarstoneBlockEntity stone && address.equals(stone.getAddress()));
	}

}
