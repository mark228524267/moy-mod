package com.arcanum.gear;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Артефакт: действует, пока лежит в инвентаре. */
public class RelicItem extends Item {
	private final String description;

	public RelicItem(String description, Settings settings) {
		super(settings);
		this.description = description;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.literal(description).formatted(Formatting.AQUA));
		tooltip.add(Text.literal("Действует из инвентаря").formatted(Formatting.GRAY));
	}
}
