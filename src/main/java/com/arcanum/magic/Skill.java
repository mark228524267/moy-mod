package com.arcanum.magic;

/** Узел дерева: заклинание (spell != null), пассив школы или характеристика игрока. */
public record Skill(String id, String group, String name, String desc, int max, int cost, String parent,
					int col, int row, Spell spell) {
	/** Цена следующего уровня при текущем уровне lvl. */
	public int priceFor(int lvl) { return cost * (lvl + 1); }
}
