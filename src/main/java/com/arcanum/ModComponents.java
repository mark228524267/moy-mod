package com.arcanum;

import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModComponents {
	/** Размер магокамня в посохе: 1 = малый, 2 = средний, 3 = большой. */
	public static final ComponentType<Integer> GEM_SIZE = Registry.register(Registries.DATA_COMPONENT_TYPE,
			Arcanum.id("gem_size"),
			ComponentType.<Integer>builder().codec(Codec.intRange(1, 3)).packetCodec(PacketCodecs.VAR_INT).build());

	public static void init() {}
}
