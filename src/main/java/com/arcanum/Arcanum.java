package com.arcanum;

import com.arcanum.magic.MagicManager;
import com.arcanum.magic.Tasks;
import com.arcanum.mob.MineSpawner;
import com.arcanum.net.Net;
import com.arcanum.world.ContinentBiomeSource;
import com.arcanum.world.ContinentGenerator;
import com.arcanum.world.Graves;
import com.arcanum.world.WorldEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.GenerationStep;

public class Arcanum implements ModInitializer {
	public static final String ID = "arcanum";

	public static Identifier id(String path) {
		return Identifier.of(ID, path);
	}

	@Override
	public void onInitialize() {
		ModComponents.init();
		ModBlocks.init();
		ModGear.init();
		ModItems.init();
		ModEntities.init();
		Net.init();
		Tasks.init();
		MagicManager.init();
		MineSpawner.init();
		Registry.register(Registries.CHUNK_GENERATOR, id("continent"), ContinentGenerator.CODEC);
		Registry.register(Registries.BIOME_SOURCE, id("continent"), ContinentBiomeSource.CODEC);
		WorldEvents.init();
		Graves.register();
		com.arcanum.world.Races.register();
		com.arcanum.gear.Affixes.register();
		com.arcanum.world.MainQuest.register();
		com.arcanum.world.Landmarks.register();
		com.arcanum.mob.BossAttacks.register();
		com.arcanum.gear.Relics.register();
		com.arcanum.world.Tower.register();
		com.arcanum.world.Waystones.register();

		// Руда магокамня (3 размера) — во всех биомах Верхнего мира
		for (String s : new String[]{"small", "medium", "large"}) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES,
					RegistryKey.of(RegistryKeys.PLACED_FEATURE, id("ore_magestone_" + s)));
		}
	}
}
