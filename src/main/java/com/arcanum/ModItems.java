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
						e.add(STONE_MINER_EGG);
						e.add(CRYSTAL_SPIDER_EGG);
						e.add(MINE_WRAITH_EGG);
					}).build());

	private static Item reg(String name, Item item) {
		return Registry.register(Registries.ITEM, Arcanum.id(name), item);
	}

	public static void init() {}
}
