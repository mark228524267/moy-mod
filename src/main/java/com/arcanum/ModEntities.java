package com.arcanum;

import com.arcanum.mob.CrystalSpiderEntity;
import com.arcanum.mob.MineWraithEntity;
import com.arcanum.mob.StoneMinerEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
	public static final EntityType<StoneMinerEntity> STONE_MINER = reg("stone_miner",
			EntityType.Builder.create(StoneMinerEntity::new, SpawnGroup.MONSTER).dimensions(0.8f, 2.3f).maxTrackingRange(8));
	public static final EntityType<CrystalSpiderEntity> CRYSTAL_SPIDER = reg("crystal_spider",
			EntityType.Builder.create(CrystalSpiderEntity::new, SpawnGroup.MONSTER).dimensions(1.3f, 0.9f).maxTrackingRange(8));
	public static final EntityType<MineWraithEntity> MINE_WRAITH = reg("mine_wraith",
			EntityType.Builder.create(MineWraithEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).maxTrackingRange(8));

	private static <T extends net.minecraft.entity.Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		return Registry.register(Registries.ENTITY_TYPE, Arcanum.id(name), b.build(name));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(STONE_MINER, StoneMinerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CRYSTAL_SPIDER, CrystalSpiderEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MINE_WRAITH, MineWraithEntity.createAttributes());
	}
}
