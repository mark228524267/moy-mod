package com.arcanum.gear;

import java.util.List;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Детали комплектов Arcanum: полный комплект из 4 деталей даёт бонус (см. GearEffects). */
public class ArcanumArmor extends ArmorItem {
	public static final String[] SET_NAME = {"Стальной комплект", "Мифриловый комплект", "Королевский комплект"};
	public static final String[] SET_INFO = {
			"Полный комплект: Сопротивление урону I",
			"Полный комплект: Скорость I и Прыгучесть I",
			"Полный комплект: Регенерация I, Огнестойкость, Сопротивление урону I"};
	private final int set;

	public ArcanumArmor(RegistryEntry<ArmorMaterial> material, ArmorItem.Type type, int set, Item.Settings settings) {
		super(material, type, settings);
		this.set = set;
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		super.appendTooltip(stack, context, tooltip, type);
		tooltip.add(Text.literal(SET_NAME[set]).formatted(Formatting.GOLD));
		tooltip.add(Text.literal(SET_INFO[set]).formatted(Formatting.GRAY));
	}
}
