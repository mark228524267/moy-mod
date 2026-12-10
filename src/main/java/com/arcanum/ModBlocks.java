package com.arcanum;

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

	private static Block reg(String name, Block block) {
		Registry.register(Registries.ITEM, Arcanum.id(name), new BlockItem(block, new Item.Settings()));
		return Registry.register(Registries.BLOCK, Arcanum.id(name), block);
	}

	public static void init() {}
}
