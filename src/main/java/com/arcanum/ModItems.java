package com.arcanum;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;
import com.arcanum.ModEntities.Stats;

public final class ModItems {
	public static final Item SMALL_MAGESTONE = reg("small_magestone", new Item(new Item.Settings()));
	public static final Item MEDIUM_MAGESTONE = reg("medium_magestone", new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));
	public static final Item LARGE_MAGESTONE = reg("large_magestone", new Item(new Item.Settings().rarity(Rarity.RARE)));

	public static final String[] STAFF_IDS = {"wooden_staff", "stone_staff", "iron_staff", "golden_staff", "diamond_staff", "netherite_staff"};
	public static final Item[] STAFFS = new Item[6];

	public static final Item STONE_MINER_EGG = reg("stone_miner_spawn_egg",
			new SpawnEggItem(ModEntities.STONE_MINER, 0x6E6E73, 0xF0A020, new Item.Settings()));
	public static final Item CRYSTAL_SPIDER_EGG = reg("crystal_spider_spawn_egg",
			new SpawnEggItem(ModEntities.CRYSTAL_SPIDER, 0x1E6E70, 0x6BFFF0, new Item.Settings()));
	public static final Item MINE_WRAITH_EGG = reg("mine_wraith_spawn_egg",
			new SpawnEggItem(ModEntities.MINE_WRAITH, 0x2A1E46, 0x7CF7FF, new Item.Settings()));

	public static final Item TARANTULA_EGG = reg("tarantula_spawn_egg",
			new SpawnEggItem(ModEntities.TARANTULA, 0x3A2A1E, 0x9A6A30, new Item.Settings()));
	public static final Item SLIME_EGG = reg("gel_slime_spawn_egg",
			new SpawnEggItem(ModEntities.SLIME, 0x7FC8FF, 0x3A78C8, new Item.Settings()));

	/** Начертанный магический круг: расходуется при касте заклинаний школы «Круги». */
	public static final Item CIRCLE_SCROLL = reg("circle_scroll", new Item(new Item.Settings().rarity(Rarity.UNCOMMON)));

	public static final Item ELIXIR_SMALL = reg("mana_elixir_small", new MagicConsumables.ManaElixir(60, new Item.Settings().maxCount(16)));
	public static final Item ELIXIR_MEDIUM = reg("mana_elixir_medium", new MagicConsumables.ManaElixir(150, new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON)));
	public static final Item ELIXIR_LARGE = reg("mana_elixir_large", new MagicConsumables.ManaElixir(320, new Item.Settings().maxCount(16).rarity(Rarity.RARE)));
	public static final Item POUCH_SMALL = reg("gold_pouch_small", new MagicConsumables.GoldPouch(100, new Item.Settings().maxCount(16)));
	public static final Item POUCH_MEDIUM = reg("gold_pouch_medium", new MagicConsumables.GoldPouch(500, new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON)));
	public static final Item POUCH_LARGE = reg("gold_pouch_large", new MagicConsumables.GoldPouch(2500, new Item.Settings().maxCount(16).rarity(Rarity.RARE)));
	public static final Item CONTINENT_MAP = reg("continent_map", new MagicConsumables.MapItem(new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));

	static {
		for (int i = 0; i < 6; i++) {
			Item.Settings s = new Item.Settings().maxCount(1).component(ModComponents.GEM_SIZE, 1)
					.rarity(i >= 4 ? Rarity.RARE : Rarity.UNCOMMON);
			if (i == 5) s = s.fireproof();
			STAFFS[i] = reg(STAFF_IDS[i], new StaffItem(i, s));
		}
	}

	public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, Arcanum.id("main"),
			FabricItemGroup.builder()
					.icon(() -> new ItemStack(MEDIUM_MAGESTONE))
					.displayName(Text.literal("Arcanum — Магия"))
					.entries((ctx, e) -> {
						e.add(ModBlocks.ORE_SMALL);
						e.add(ModBlocks.ORE_MEDIUM);
						e.add(ModBlocks.ORE_LARGE);
						e.add(SMALL_MAGESTONE);
						e.add(MEDIUM_MAGESTONE);
						e.add(LARGE_MAGESTONE);
						for (Item staff : STAFFS) {
							for (int g = 1; g <= 3; g++) {
								ItemStack st = new ItemStack(staff);
								st.set(ModComponents.GEM_SIZE, g);
								e.add(st);
							}
						}
						e.add(CONTINENT_MAP);
						e.add(ELIXIR_SMALL); e.add(ELIXIR_MEDIUM); e.add(ELIXIR_LARGE);
						e.add(POUCH_SMALL); e.add(POUCH_MEDIUM); e.add(POUCH_LARGE);
						for (Item it : ModGear.SWORDS) e.add(it);
						for (Item[] set : ModGear.ARMOR) for (Item it : set) e.add(it);
						e.add(ModBlocks.DUNGEON_GATE);
						e.add(ModBlocks.MAGE_TABLE);
						e.add(ModBlocks.WAYSTONE);
						for (Item sigil : com.arcanum.gear.Relics.SIGILS) e.add(sigil);
						for (Item relic : com.arcanum.gear.Relics.ALL) e.add(relic);
						e.add(CIRCLE_SCROLL);
						for (Stats st : ModEntities.MOBS) e.add(Registries.ITEM.get(Arcanum.id(st.id() + "_spawn_egg")));
						e.add(STONE_MINER_EGG);
						e.add(CRYSTAL_SPIDER_EGG);
						e.add(MINE_WRAITH_EGG);
						e.add(TARANTULA_EGG);
						e.add(SLIME_EGG);
					}).build());

	static {
		for (Stats st : ModEntities.MOBS) {
			reg(st.id() + "_spawn_egg", new SpawnEggItem(ModEntities.MOB_TYPES.get(st.id()), st.egg1(), st.egg2(), new Item.Settings()));
		}
	}

	private static Item reg(String name, Item item) {
		return Registry.register(Registries.ITEM, Arcanum.id(name), item);
	}

	public static void init() {}
}
