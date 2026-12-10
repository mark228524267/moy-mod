package com.arcanum;

import com.arcanum.magic.MagicManager;
import com.arcanum.magic.Tasks;
import com.arcanum.mob.MineSpawner;
import com.arcanum.net.Net;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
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
		ModItems.init();
		ModEntities.init();
		Net.init();
		Tasks.init();
		MagicManager.init();
		MineSpawner.init();

		// Руда магокамня (3 размера) — во всех биомах Верхнего мира
		for (String s : new String[]{"small", "medium", "large"}) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES,
					RegistryKey.of(RegistryKeys.PLACED_FEATURE, id("ore_magestone_" + s)));
		}
	}
}
