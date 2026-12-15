package com.arcanum;

import com.arcanum.world.DungeonPortalBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.math.intprovider.UniformIntProvider;

public final class ModBlocks {
	// Малая руда — как золотая (твёрдость 3, нужна железная кирка)
	public static final Block ORE_SMALL = reg("magestone_ore_small", new ExperienceDroppingBlock(
			UniformIntProvider.create(1, 4), AbstractBlock.Settings.copy(Blocks.GOLD_ORE).luminance(s -> 2)));
	// Средняя — реже, твёрже, нужна алмазная кирка
	public static final Block ORE_MEDIUM = reg("magestone_ore_medium", new ExperienceDroppingBlock(
			UniformIntProvider.create(3, 6), AbstractBlock.Settings.copy(Blocks.GOLD_ORE).strength(4.0f, 4.0f).luminance(s -> 4)));
	// Большая — самая редкая и твёрдая
	public static final Block ORE_LARGE = reg("magestone_ore_large", new ExperienceDroppingBlock(
			UniformIntProvider.create(5, 9), AbstractBlock.Settings.copy(Blocks.GOLD_ORE).strength(5.0f, 6.0f).luminance(s -> 7)));

	/** Стол мага: на нём чертят магические круги на бумаге (бумага + чернильный мешок). */
	public static final Block MAGE_TABLE = reg("mage_table", new com.arcanum.world.MageTableBlock(AbstractBlock.Settings.copy(Blocks.CRAFTING_TABLE).luminance(s -> 6)));

	/** Путевой камень: перемещение между открытыми камнями. */
	public static final Block WAYSTONE = reg("waystone", new com.arcanum.world.WaystoneBlock(
			AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).nonOpaque().luminance(s -> 9)));

	/** Ядро испытания Башни. */
	public static final Block TRIAL_CORE = reg("trial_core", new com.arcanum.world.TrialCoreBlock(portal()));

	private static AbstractBlock.Settings portal() {
		return AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).dropsNothing().luminance(s -> 10);
	}

	public static final Block DUNGEON_GATE = reg("dungeon_gate", new DungeonPortalBlock(portal(), DungeonPortalBlock.Mode.GATE));
	public static final Block DUNGEON_DOWN = reg("dungeon_down", new DungeonPortalBlock(portal(), DungeonPortalBlock.Mode.DOWN));
	public static final Block DUNGEON_UP = reg("dungeon_up", new DungeonPortalBlock(portal(), DungeonPortalBlock.Mode.UP));

	private static Block reg(String name, Block block) {
		Registry.register(Registries.ITEM, Arcanum.id(name), new BlockItem(block, new Item.Settings()));
		return Registry.register(Registries.BLOCK, Arcanum.id(name), block);
	}

	public static void init() {}
}
