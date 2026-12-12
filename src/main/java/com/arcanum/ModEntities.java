package com.arcanum;

import com.arcanum.mob.*;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.Map;

public final class ModEntities {
	public record Stats(String id, double hp, double dmg, double speed, double armor, double kb, float w, float h, int egg1, int egg2, int spawnWeight) {}

	/** Новые мобы: гуманоиды с общим классом DungeonMob (живут в подземельях, часть — и на поверхности). */
	public static final Stats[] MOBS = {
			new Stats("goblin", 18, 3, 0.32, 0, 0.0, 0.6f, 1.5f, 0x3E7A2E, 0x1C3A12, 25),
			new Stats("bandit", 26, 5, 0.28, 2, 0.0, 0.6f, 1.95f, 0x6B4A2B, 0xA03020, 14),
			new Stats("orc", 50, 8, 0.25, 4, 0.3, 0.8f, 2.1f, 0x4F6B3A, 0x8A8A8A, 8),
			new Stats("ghoul", 34, 6, 0.30, 0, 0.0, 0.6f, 1.95f, 0x7A7A66, 0x3A4A2A, 9),
			new Stats("skeleton_knight", 40, 7, 0.26, 8, 0.2, 0.6f, 1.99f, 0xC9C9C0, 0x5A5A66, 8),
			new Stats("cultist", 24, 6, 0.26, 0, 0.0, 0.6f, 1.95f, 0x4A1E6B, 0xB070E0, 6),
			new Stats("dark_knight", 70, 11, 0.27, 12, 0.6, 0.7f, 2.0f, 0x1E1E26, 0x7A1A1A, 3),
			new Stats("golem_guardian", 120, 16, 0.22, 10, 1.0, 1.1f, 2.8f, 0x7A7A7A, 0x30A0B0, 0),
			new Stats("cyclops", 170, 14, 0.23, 4, 0.8, 1.4f, 3.4f, 0x9A7A66, 0x3A2A22, 2),
			new Stats("minotaur", 100, 12, 0.28, 6, 0.6, 0.9f, 2.6f, 0x4A2E1E, 0xE8DCC0, 3),
			new Stats("hellhound", 38, 7, 0.38, 2, 0.1, 0.8f, 0.9f, 0x2A1A18, 0xFF7A18, 5),
			new Stats("hydra", 230, 16, 0.22, 8, 1.0, 3.0f, 5.5f, 0x3A3A2E, 0xE06A18, 0),
			new Stats("necromancer", 40, 7, 0.26, 2, 0.0, 0.6f, 1.95f, 0x2A2A3A, 0x6AE0A0, 0),
			new Stats("werewolf", 60, 9, 0.40, 2, 0.2, 0.8f, 2.0f, 0x5A4A3A, 0xD8C040, 4),
			new Stats("shadow_assassin", 36, 10, 0.36, 1, 0.0, 0.6f, 1.95f, 0x14141C, 0x8B3CC4, 0),
			new Stats("ice_giant", 190, 15, 0.22, 6, 0.9, 1.5f, 3.6f, 0x9AC8E8, 0x3A78C8, 0)};

	private static final Map<String, Stats> BY_ID = new HashMap<>();
	public static final Map<String, EntityType<DungeonMob>> MOB_TYPES = new HashMap<>();
	/** Виды боссов подземелий (у каждого подземелья свой босс; на 50 этаже — гигантская слизь). */
	public static final String[] BOSS_KINDS = {"skeleton_knight", "golem_guardian", "cultist", "ghoul", "hydra", "dark_knight", "cyclops", "minotaur", "tarantula", "orc", "hellhound", "slime"};
	public static final Map<String, EntityType<DungeonBossEntity>> BOSS_TYPES = new HashMap<>();

	/** Какой босс охраняет этаж f подземелья d. */
	public static final String[] BOSS_ORDER = {"skeleton_knight", "golem_guardian", "tarantula", "dark_knight", "minotaur", "cyclops", "hydra", "hydra"};

	public static String bossKind(int d, int f) {
		if (f == 50) return "slime";
		return BOSS_ORDER[Math.max(0, Math.min(BOSS_ORDER.length - 1, (f - 1) * BOSS_ORDER.length / 100))];
	}

	public static final EntityType<StoneMinerEntity> STONE_MINER = reg("stone_miner",
			EntityType.Builder.create(StoneMinerEntity::new, SpawnGroup.MONSTER).dimensions(0.8f, 2.3f).maxTrackingRange(8));
	public static final EntityType<CrystalSpiderEntity> CRYSTAL_SPIDER = reg("crystal_spider",
			EntityType.Builder.create(CrystalSpiderEntity::new, SpawnGroup.MONSTER).dimensions(1.3f, 0.9f).maxTrackingRange(8));
	public static final EntityType<MineWraithEntity> MINE_WRAITH = reg("mine_wraith",
			EntityType.Builder.create(MineWraithEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).maxTrackingRange(8));

	public static final EntityType<TarantulaEntity> TARANTULA = reg("tarantula",
			EntityType.Builder.create(TarantulaEntity::new, SpawnGroup.MONSTER).dimensions(1.8f, 1.1f).maxTrackingRange(8));
	public static final EntityType<GelSlimeEntity> SLIME = reg("gel_slime",
			EntityType.Builder.create(GelSlimeEntity::new, SpawnGroup.MONSTER).dimensions(2.04f, 2.04f).maxTrackingRange(8));

	/** Визуальный эффект заклинания (шар, струя, луч, круг) — рисуется на клиенте, урона не наносит. */
	public static final EntityType<com.arcanum.magic.SpellFxEntity> SPELL_FX = reg("spell_fx",
			EntityType.Builder.create(com.arcanum.magic.SpellFxEntity::new, SpawnGroup.MISC).dimensions(0.25f, 0.25f)
					.maxTrackingRange(8).trackingTickInterval(1).makeFireImmune());

	public static final EntityType<DungeonBossEntity> DUNGEON_BOSS = reg("dungeon_boss",
			EntityType.Builder.create(DungeonBossEntity::new, SpawnGroup.MONSTER).dimensions(1.0f, 2.8f).maxTrackingRange(10));

	public static final String[] NPC_IDS = {"citizen", "smith", "merchant", "king", "guard"};
	public static final Map<String, EntityType<CitizenEntity>> NPCS = new HashMap<>();

	static {
		for (Stats s : MOBS) {
			BY_ID.put(s.id(), s);
			MOB_TYPES.put(s.id(), reg(s.id(), EntityType.Builder.create(DungeonMob::new, SpawnGroup.MONSTER)
					.dimensions(s.w(), s.h()).maxTrackingRange(8)));
		}
		for (String k : BOSS_KINDS) {
			Stats st = BY_ID.get(k);
			float sc = 1.6f;
			float bw = st != null ? st.w() * sc : k.equals("slime") ? 0.9f : 3.2f, bh = st != null ? st.h() * sc : k.equals("slime") ? 0.9f : 2.0f;
			if (k.equals("hydra")) { bw = 5.5f; bh = 6.0f; }
			if (k.equals("tarantula")) { bw = 5.4f; bh = 3.3f; }
			BOSS_TYPES.put(k, reg("boss_" + k, EntityType.Builder.create(DungeonBossEntity::new, SpawnGroup.MONSTER).dimensions(bw, bh).maxTrackingRange(10)));
		}
		for (String id : NPC_IDS) {
			NPCS.put(id, reg(id, EntityType.Builder.create(CitizenEntity::new, SpawnGroup.CREATURE).dimensions(0.6f, 1.95f).maxTrackingRange(8)));
		}
	}

	public static Stats stats(String id) { return BY_ID.get(id); }

	private static <T extends Entity> EntityType<T> reg(String name, EntityType.Builder<T> b) {
		return Registry.register(Registries.ENTITY_TYPE, Arcanum.id(name), b.build(name));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(STONE_MINER, StoneMinerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CRYSTAL_SPIDER, CrystalSpiderEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(MINE_WRAITH, MineWraithEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(TARANTULA, TarantulaEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(SLIME, HostileEntity.createHostileAttributes());
		for (Stats s : MOBS) {
			EntityType<DungeonMob> t = MOB_TYPES.get(s.id());
			FabricDefaultAttributeRegistry.register(t, DungeonMob.attrs(s));
			if (s.spawnWeight() > 0) {
				SpawnRestriction.register(t, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
				BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, t, s.spawnWeight(), 1, 3);
			}
		}
		FabricDefaultAttributeRegistry.register(DUNGEON_BOSS, DungeonMob.attrs(new Stats("boss", 200, 10, 0.28, 4, 0.9, 1.0f, 2.8f, 0, 0, 0)));
		for (EntityType<DungeonBossEntity> t : BOSS_TYPES.values()) FabricDefaultAttributeRegistry.register(t, DungeonMob.attrs(new Stats("boss", 200, 10, 0.28, 4, 0.9, 1.0f, 2.8f, 0, 0, 0)));
		for (EntityType<CitizenEntity> t : NPCS.values()) FabricDefaultAttributeRegistry.register(t, CitizenEntity.createAttributes());
	}
}
