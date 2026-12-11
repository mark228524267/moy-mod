package com.arcanum;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Rarity;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.block.Block;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.sound.SoundEvent;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;

/** Кастомные мечи (5 ступеней) и комплекты брони (3 ступени), продаются у кузнецов. */
public final class ModGear {
	public static final String[] SWORD_IDS = {"steel_sword", "knight_sword", "mithril_sword", "moon_sword", "royal_sword"};
	public static final Item[] SWORDS = new Item[5];

	public static final String[] SETS = {"steel", "mithril", "royal"};
	public static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};
	/** ARMOR[набор][деталь]: шлем, нагрудник, поножи, ботинки. */
	public static final Item[][] ARMOR = new Item[3][4];

	private enum Tier implements ToolMaterial {
		STEEL(900, 6.5f, 2.5f, 12, "incorrect_for_iron_tool", Items.IRON_INGOT),
		KNIGHT(1300, 7.0f, 3.5f, 14, "incorrect_for_iron_tool", Items.IRON_INGOT),
		MITHRIL(2000, 8.0f, 5.0f, 18, "incorrect_for_diamond_tool", Items.DIAMOND),
		MOON(2600, 9.0f, 6.5f, 22, "incorrect_for_diamond_tool", Items.DIAMOND),
		ROYAL(3500, 10.0f, 8.0f, 25, "incorrect_for_netherite_tool", Items.NETHERITE_INGOT);

		private final int durability;
		private final float speed, damage;
		private final int ench;
		private final String inverse;
		private final Item repair;

		Tier(int durability, float speed, float damage, int ench, String inverse, Item repair) {
			this.durability = durability; this.speed = speed; this.damage = damage; this.ench = ench; this.inverse = inverse; this.repair = repair;
		}

		@Override public int getDurability() { return durability; }
		@Override public float getMiningSpeedMultiplier() { return speed; }
		@Override public float getAttackDamage() { return damage; }
		@Override public TagKey<Block> getInverseTag() { return TagKey.of(RegistryKeys.BLOCK, Identifier.ofVanilla(inverse)); }
		@Override public int getEnchantability() { return ench; }
		@Override public Ingredient getRepairIngredient() { return Ingredient.ofItems(repair); }
	}

	private static RegistryEntry<ArmorMaterial> armorMaterial(String name, int helmet, int chest, int legs, int boots,
															  int ench, float toughness, float kb, Item repair) {
		Map<ArmorItem.Type, Integer> def = new EnumMap<>(ArmorItem.Type.class);
		def.put(ArmorItem.Type.HELMET, helmet);
		def.put(ArmorItem.Type.CHESTPLATE, chest);
		def.put(ArmorItem.Type.LEGGINGS, legs);
		def.put(ArmorItem.Type.BOOTS, boots);
		def.put(ArmorItem.Type.BODY, chest);
		RegistryEntry<SoundEvent> snd = Registries.SOUND_EVENT.getEntry(Identifier.ofVanilla("item.armor.equip_iron")).orElseThrow();
		Supplier<Ingredient> rep = () -> Ingredient.ofItems(repair);
		ArmorMaterial mat = new ArmorMaterial(def, ench, snd, rep, List.of(new ArmorMaterial.Layer(Arcanum.id(name))), toughness, kb);
		return Registry.registerReference(Registries.ARMOR_MATERIAL, Arcanum.id(name), mat);
	}

	static {
		Tier[] tiers = Tier.values();
		Rarity[] rar = {Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.RARE, Rarity.EPIC};
		for (int i = 0; i < 5; i++) {
			SWORDS[i] = Registry.register(Registries.ITEM, Arcanum.id(SWORD_IDS[i]), new com.arcanum.gear.ArcanumSword(tiers[i], i,
					new Item.Settings().rarity(rar[i]).attributeModifiers(SwordItem.createAttributeModifiers(tiers[i], 3, -2.4f))));
		}
		RegistryEntry<ArmorMaterial>[] mats = new RegistryEntry[]{
				armorMaterial("steel", 2, 6, 5, 2, 12, 0.0f, 0.0f, Items.IRON_INGOT),
				armorMaterial("mithril", 3, 8, 6, 3, 20, 1.5f, 0.0f, Items.DIAMOND),
				armorMaterial("royal", 4, 9, 7, 4, 25, 3.0f, 0.1f, Items.NETHERITE_INGOT)};
		int[] factor = {18, 34, 40};
		ArmorItem.Type[] types = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
		for (int s = 0; s < 3; s++) {
			for (int p = 0; p < 4; p++) {
				ARMOR[s][p] = Registry.register(Registries.ITEM, Arcanum.id(SETS[s] + "_" + PIECES[p]),
						new com.arcanum.gear.ArcanumArmor(mats[s], types[p], s, new Item.Settings().rarity(s == 2 ? Rarity.EPIC : s == 1 ? Rarity.RARE : Rarity.UNCOMMON)
								.maxDamage(types[p].getMaxDamage(factor[s]))));
			}
		}
	}

	public static void init() { com.arcanum.gear.GearEffects.init(); }
}
