package com.arcanum.magic;

import java.util.*;

/** Все навыки: по 3 заклинания + мастерство в каждой из 7 школ и 9 характеристик игрока. */
public final class Skills {
	public static final String STATS = "STATS";
	public static final List<Skill> ALL = new ArrayList<>();
	public static final Map<String, Skill> BY_ID = new LinkedHashMap<>();

	private static void add(Skill s) { ALL.add(s); BY_ID.put(s.id(), s); }

	static {
		for (School sc : School.values()) {
			List<Spell> sp = Spells.of(sc);
			Spell a = sp.get(0), b = sp.get(1), c = sp.get(2);
			add(new Skill(a.id(), sc.name(), a.name(), a.desc(), 4, 1, null, 1, 0, a));
			add(new Skill(sc.masteryId(), sc.name(), "Мастерство: " + sc.ru, "+8% к силе всех заклинаний школы за уровень.", 5, 2, a.id(), 0, 1, null));
			add(new Skill(b.id(), sc.name(), b.name(), b.desc(), 4, 2, a.id(), 2, 1, b));
			add(new Skill(c.id(), sc.name(), c.name(), c.desc(), 4, 3, b.id(), 2, 2, c));
		}
		stat("sword", "Владение мечом", "+7% урона и +2% скорости атаки с мечом в руке за уровень.", 10, 0, 0);
		stat("strength", "Сила", "+0.5 к урону в ближнем бою за уровень.", 10, 1, 0);
		stat("vitality", "Живучесть", "+2 к максимуму здоровья (1 сердце) за уровень.", 10, 2, 0);
		stat("armor", "Стойкость", "+1 к броне за уровень.", 10, 3, 0);
		stat("agility", "Ловкость", "+3% к скорости передвижения за уровень.", 10, 0, 1);
		stat("mana", "Запас маны", "+20 к максимуму маны за уровень.", 10, 1, 1);
		stat("focus", "Концентрация", "+0.6 маны в секунду за уровень.", 10, 2, 1);
		stat("wisdom", "Мудрость", "+10% очков за убийства за уровень.", 10, 3, 1);
		stat("haste", "Скороговорка", "-4% перезарядки заклинаний за уровень.", 10, 0, 2);
	}

	private static void stat(String id, String name, String desc, int max, int col, int row) {
		add(new Skill(id, STATS, name, desc, max, 1, null, col, row, null));
	}

	public static List<Skill> group(String g) {
		List<Skill> out = new ArrayList<>();
		for (Skill s : ALL) if (s.group().equals(g)) out.add(s);
		return out;
	}

	public static void init() {}
}
