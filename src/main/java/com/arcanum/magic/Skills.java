package com.arcanum.magic;

import java.util.*;

/** Все навыки: по 50 заклинаний (10 рядов по 5) + мастерство в каждой из 7 школ и 9 характеристик игрока. */
public final class Skills {
	public static final String STATS = "STATS";
	public static final List<Skill> ALL = new ArrayList<>();
	public static final Map<String, Skill> BY_ID = new LinkedHashMap<>();

	private static void add(Skill s) { ALL.add(s); BY_ID.put(s.id(), s); }

	static {
		for (School sc : School.values()) {
			List<Spell> sp = Spells.of(sc);
			for (Spell x : sp) {
				int tier = x.index() / 5, col = x.index() % 5;
				int ci = x.index();
				// одно стартовое заклинание, дальше дерево ветвится: 0 → (1,2) → (3,4) и вниз по колонкам
				int pi = ci == 0 ? -1 : tier > 0 ? ci - 5 : (col == 1 || col == 2) ? 0 : col == 3 ? 1 : 2;
				String parent = pi < 0 ? null : sp.get(pi).id();
				add(new Skill(x.id(), sc.name(), x.name(), x.desc(), 4, tier + 1, parent, col, tier, x));
			}
			add(new Skill(sc.masteryId(), sc.name(), "Мастерство: " + sc.ru, "+8% к силе всех заклинаний школы за уровень.", 5, 6, null, 5, 0, null));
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

	/** Электричество открывается, когда мастерство любой другой школы достигло 5 уровня. */
	public static boolean lightningOpen(java.util.function.Function<String, Integer> lvl) {
		for (School s : School.values()) {
			if (s != School.LIGHTNING && lvl.apply(s.masteryId()) >= 5) return true;
		}
		return false;
	}

	/** Магия кругов открывается, когда в какой-нибудь одной школе изучены все 50 заклинаний. */
	public static boolean circleOpen(java.util.function.Function<String, Integer> lvl) {
		for (School s : School.values()) {
			if (s == School.CIRCLE) continue;
			boolean all = true;
			for (Spell sp : Spells.of(s)) if (lvl.apply(sp.id()) < 1) { all = false; break; }
			if (all) return true;
		}
		return false;
	}

	public static List<Skill> group(String g) {
		List<Skill> out = new ArrayList<>();
		for (Skill s : ALL) if (s.group().equals(g)) out.add(s);
		return out;
	}

	public static void init() {}
}
