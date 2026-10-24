package net.harou.starstones.registry;

import net.harou.starstones.StarStones;
import net.harou.starstones.address.Address;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public class ModDataComponents {

	// The Starstone a scroll was inscribed at
	public static final DataComponentType<Address> ADDRESS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		StarStones.asResource("address"), DataComponentType.<Address> builder()
			.persistent(Address.CODEC)
			.networkSynchronized(Address.STREAM_CODEC)
			.build());

	public static void init() {
	}

}
