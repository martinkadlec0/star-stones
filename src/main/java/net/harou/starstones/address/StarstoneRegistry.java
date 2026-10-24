package net.harou.starstones.address;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
 * Which address belongs to which Starstone, for the whole server. Addresses are unique across all dimensions. A stone
 * picked up with Carry On keeps its address while carried, and takes it to where it is placed.
 */
public class StarstoneRegistry extends SavedData {

	private record Entry(Address address, GlobalPos pos, boolean carried) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Address.CODEC.fieldOf("address")
				.forGetter(Entry::address),
			GlobalPos.CODEC.fieldOf("pos")
				.forGetter(Entry::pos),
			Codec.BOOL.optionalFieldOf("carried", false)
				.forGetter(Entry::carried))
			.apply(instance, Entry::new));
	}

	private static final Codec<StarstoneRegistry> CODEC = Entry.CODEC.listOf()
		.xmap(StarstoneRegistry::new, StarstoneRegistry::entries);

	// No datafixer: Fabric API skips fixing saved data without a type
	public static final SavedDataType<StarstoneRegistry> TYPE =
		new SavedDataType<>(StarStones.asResource("starstones"), StarstoneRegistry::new, CODEC, null);

	private final Map<Address, GlobalPos> stones = new HashMap<>();
	private int changes;
	// Picked up with Carry On, registered at the position they were picked up from
	private final Set<Address> carried = new HashSet<>();

	public StarstoneRegistry() {
	}

	private StarstoneRegistry(List<Entry> entries) {
		entries.forEach(entry -> {
			stones.put(entry.address(), entry.pos());
			if (entry.carried())
				carried.add(entry.address());
		});
	}

	private List<Entry> entries() {
		return stones.entrySet()
			.stream()
			.map(entry -> new Entry(entry.getKey(), entry.getValue(), carried.contains(entry.getKey())))
			.toList();
	}

	@Override
	public void setDirty() {
		super.setDirty();
		changes++;
	}

	/**
	 * Goes up with every change, for things that follow the stones (the BlueMap markers).
	 */
	public int changes() {
		return changes;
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
	 * The addresses registered at a position: one, unless stones there went away without freeing theirs.
	 */
	public List<Address> addressesAt(GlobalPos pos) {
		return stones.entrySet()
			.stream()
			.filter(entry -> entry.getValue()
				.equals(pos))
			.map(Map.Entry::getKey)
			.toList();
	}

	public boolean isCarried(Address address) {
		return carried.contains(address);
	}

	/**
	 * All stones by address, for the commands.
	 */
	public Map<Address, GlobalPos> stones() {
		return Collections.unmodifiableMap(stones);
	}

	/**
	 * Keeps the address if it is free, already belongs to the stone, or belongs to a carried stone (which is placed here),
	 * otherwise picks a new random one.
	 *
	 * @return the address, or null if all of them are taken
	 */
	@Nullable
	public Address claim(@Nullable Address wanted, GlobalPos pos, RandomSource random) {
		if (wanted != null) {
			GlobalPos owner = stones.get(wanted);
			if (owner == null || owner.equals(pos) || carried.contains(wanted)) {
				if (carried.remove(wanted))
					setDirty();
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
	 * The stone at that position was picked up: it keeps its address until it is placed again.
	 */
	public void pickUp(Address address, GlobalPos pos) {
		if (pos.equals(stones.get(address)) && carried.add(address))
			setDirty();
	}

	/**
	 * Frees the address, if it still belongs to the stone at that position.
	 *
	 * @return whether it did
	 */
	public boolean release(Address address, GlobalPos pos) {
		if (!stones.remove(address, pos))
			return false;
		carried.remove(address);
		setDirty();
		return true;
	}

}
