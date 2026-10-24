package net.harou.starstones.address;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.harou.starstones.StarStones;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Which address belongs to which Starstone, for the whole server. Addresses are unique across all dimensions.
 */
public class StarstoneRegistry extends SavedData {

	private record Entry(Address address, GlobalPos pos) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Address.CODEC.fieldOf("address")
				.forGetter(Entry::address),
			GlobalPos.CODEC.fieldOf("pos")
				.forGetter(Entry::pos))
			.apply(instance, Entry::new));
	}

	private static final Codec<StarstoneRegistry> CODEC = Entry.CODEC.listOf()
		.xmap(StarstoneRegistry::new, StarstoneRegistry::entries);

	// No datafixer: Fabric API skips fixing saved data without a type
	public static final SavedDataType<StarstoneRegistry> TYPE =
		new SavedDataType<>(StarStones.asResource("starstones"), StarstoneRegistry::new, CODEC, null);

	private final Map<Address, GlobalPos> stones = new HashMap<>();

	public StarstoneRegistry() {
	}

	private StarstoneRegistry(List<Entry> entries) {
		entries.forEach(entry -> stones.put(entry.address(), entry.pos()));
	}

	private List<Entry> entries() {
		return stones.entrySet()
			.stream()
			.map(entry -> new Entry(entry.getKey(), entry.getValue()))
			.toList();
	}

	public static StarstoneRegistry get(MinecraftServer server) {
		return server.getDataStorage()
			.computeIfAbsent(TYPE);
	}

	@Nullable
	public GlobalPos find(Address address) {
		return stones.get(address);
	}

	/**
	 * All stones by address, for the commands.
	 */
	public Map<Address, GlobalPos> stones() {
		return Collections.unmodifiableMap(stones);
	}

	/**
	 * Keeps the address if it is free or already belongs to the stone, otherwise picks a new random one.
	 *
	 * @return the address, or null if all of them are taken
	 */
	@Nullable
	public Address claim(@Nullable Address wanted, GlobalPos pos, RandomSource random) {
		if (wanted != null) {
			GlobalPos owner = stones.get(wanted);
			if (owner == null || owner.equals(pos)) {
				put(wanted, pos);
				return wanted;
			}
		}

		if (stones.size() >= Address.VALID_COUNT) {
			StarStones.LOGGER.warn("All Starstone addresses are taken, the stone at {} gets none", pos);
			return null;
		}
		Address address = Address.random(random);
		while (stones.containsKey(address))
			address = address.next();
		put(address, pos);
		return address;
	}

	private void put(Address address, GlobalPos pos) {
		if (!pos.equals(stones.put(address, pos)))
			setDirty();
	}

	/**
	 * Frees the address, if it still belongs to the stone at that position.
	 */
	public void release(Address address, GlobalPos pos) {
		if (stones.remove(address, pos))
			setDirty();
	}

}
