package com.arcanum.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

import java.util.Arrays;
import java.util.stream.Stream;

/** Биомы материка по тому же рельефу, что и генератор (id биомов задаются в JSON пресета мира). */
public class ContinentBiomeSource extends BiomeSource {
	public static final MapCodec<ContinentBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Biome.REGISTRY_CODEC.fieldOf("deep_ocean").forGetter(s -> s.b[0]),
			Biome.REGISTRY_CODEC.fieldOf("ocean").forGetter(s -> s.b[1]),
			Biome.REGISTRY_CODEC.fieldOf("beach").forGetter(s -> s.b[2]),
			Biome.REGISTRY_CODEC.fieldOf("plains").forGetter(s -> s.b[3]),
			Biome.REGISTRY_CODEC.fieldOf("forest").forGetter(s -> s.b[4]),
			Biome.REGISTRY_CODEC.fieldOf("taiga").forGetter(s -> s.b[5]),
			Biome.REGISTRY_CODEC.fieldOf("desert").forGetter(s -> s.b[6]),
			Biome.REGISTRY_CODEC.fieldOf("swamp").forGetter(s -> s.b[7]),
			Biome.REGISTRY_CODEC.fieldOf("mountains").forGetter(s -> s.b[8])
	).apply(i, ContinentBiomeSource::new));

	private final RegistryEntry<Biome>[] b;

	@SuppressWarnings("unchecked")
	public ContinentBiomeSource(RegistryEntry<Biome> deep, RegistryEntry<Biome> ocean, RegistryEntry<Biome> beach,
								RegistryEntry<Biome> plains, RegistryEntry<Biome> forest, RegistryEntry<Biome> taiga,
								RegistryEntry<Biome> desert, RegistryEntry<Biome> swamp, RegistryEntry<Biome> mountains) {
		this.b = (RegistryEntry<Biome>[]) new RegistryEntry[]{deep, ocean, beach, plains, forest, taiga, desert, swamp, mountains};
	}

	@Override
	public MapCodec<? extends BiomeSource> getCodec() { return CODEC; }

	@Override
	public Stream<RegistryEntry<Biome>> biomeStream() { return Arrays.stream(b); }

	@Override
	public RegistryEntry<Biome> getBiome(int x, int y, int z, MultiNoiseUtil.MultiNoiseSampler noise) {
		return b[ContinentTerrain.biome((x << 2) + 2, (z << 2) + 2)];
	}
}
