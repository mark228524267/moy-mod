package com.arcanum.magic;

public record Spell(String id, School school, int index, String name, String desc, int mana, int cooldown, Cast fn) {
	@FunctionalInterface
	public interface Cast {
		void cast(Ctx c);
	}
}
