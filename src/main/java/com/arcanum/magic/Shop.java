package com.arcanum.magic;

import com.arcanum.ModComponents;
import com.arcanum.ModGear;
import com.arcanum.ModItems;
import com.arcanum.StaffItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Каталог магазинов: кузнец (мечи и броня) и торговец (эликсиры, посохи, припасы). */
public final class Shop {
	public record Entry(String id, String role, String name, int price, Supplier<ItemStack> stack) {}

	private static final List<Entry> ALL = new ArrayList<>();

	private static void add(String id, String role, String name, int price, Supplier<ItemStack> s) {
		ALL.add(new Entry(id, role, name, price, s));
	}

	private static ItemStack staff(int tier, int gem) {
		ItemStack s = new ItemStack(ModItems.STAFFS[tier]);
		s.set(ModComponents.GEM_SIZE, gem);
		return s;
	}

	static {
		String[] swordRu = {"Стальной меч", "Рыцарский меч", "Клинок мифрила", "Лунный клинок", "Королевский меч"};
		int[] swordPrice = {250, 700, 2000, 5000, 12000};
		for (int i = 0; i < 5; i++) {
			final int fi = i;
			add("sword" + i, "smith", swordRu[i], swordPrice[i], () -> new ItemStack(ModGear.SWORDS[fi]));
		}
		String[][] armorRu = {
				{"Стальной шлем", "Стальной нагрудник", "Стальные поножи", "Стальные ботинки"},
				{"Мифриловый шлем", "Мифриловый нагрудник", "Мифриловые поножи", "Мифриловые ботинки"},
				{"Королевский шлем", "Королевский нагрудник", "Королевские поножи", "Королевские ботинки"}};
		int[][] armorPrice = {{150, 260, 220, 130}, {600, 1000, 850, 500}, {2000, 3200, 2800, 1700}};
		for (int s = 0; s < 3; s++) {
			for (int p = 0; p < 4; p++) {
				final int fs = s, fp = p;
				add("armor" + s + "_" + p, "smith", armorRu[s][p], armorPrice[s][p], () -> new ItemStack(ModGear.ARMOR[fs][fp]));
			}
		}
		add("shield", "smith", "Щит", 120, () -> new ItemStack(Items.SHIELD));
		add("bow", "smith", "Лук", 100, () -> new ItemStack(Items.BOW));
		add("arrows", "smith", "Стрелы (64)", 80, () -> new ItemStack(Items.ARROW, 64));

		add("elixir_s", "merchant", "Малый эликсир маны (60)", 60, () -> new ItemStack(ModItems.ELIXIR_SMALL));
		add("elixir_m", "merchant", "Средний эликсир маны (150)", 150, () -> new ItemStack(ModItems.ELIXIR_MEDIUM));
		add("elixir_l", "merchant", "Большой эликсир маны (320)", 320, () -> new ItemStack(ModItems.ELIXIR_LARGE));
		int[][] staffs = {{0, 1, 300}, {1, 1, 600}, {2, 1, 1200}, {3, 1, 2500}, {2, 2, 2500}, {4, 1, 6000}, {4, 2, 9000}, {5, 3, 40000}};
		for (int[] st : staffs) {
			add("staff" + st[0] + "_" + st[1], "merchant", StaffItem.TIERS[st[0]] + " посох, " + StaffItem.GEMS[st[1] - 1] + " камень", st[2], () -> staff(st[0], st[1]));
		}
		add("bread", "merchant", "Хлеб (8)", 40, () -> new ItemStack(Items.BREAD, 8));
		add("apple", "merchant", "Золотое яблоко", 250, () -> new ItemStack(Items.GOLDEN_APPLE));
		add("torch", "merchant", "Факелы (32)", 30, () -> new ItemStack(Items.TORCH, 32));
	}

	public static List<Entry> of(String role) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : ALL) if (e.role().equals(role)) out.add(e);
		return out;
	}

	public static Entry find(String id) {
		for (Entry e : ALL) if (e.id().equals(id)) return e;
		return null;
	}
}
