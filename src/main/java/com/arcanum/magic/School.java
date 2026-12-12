package com.arcanum.magic;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;

import java.util.function.Supplier;

public enum School {
	WATER("Вода", 0x3FA7FF, "entity.player.splash.high_speed", () -> ParticleTypes.SPLASH),
	EARTH("Земля", 0xA67C45, "block.gravel.break", () -> ParticleTypes.COMPOSTER),
	FIRE("Огонь", 0xFF5A1F, "item.firecharge.use", () -> ParticleTypes.FLAME),
	AIR("Воздух", 0xD6EEF5, "entity.breeze.shoot", () -> ParticleTypes.CLOUD),
	DARK("Тьма", 0x8B3CC4, "entity.wither.shoot", () -> ParticleTypes.SQUID_INK),
	LIGHT("Свет", 0xFFE680, "entity.evoker.cast_spell", () -> ParticleTypes.END_ROD),
	LIGHTNING("Электричество", 0xFFF23A, "entity.lightning_bolt.thunder", () -> ParticleTypes.ELECTRIC_SPARK),
	/** Магия кругов: открывается после полного изучения одной школы; сильнее высших заклинаний, но каждый каст тратит начертанный круг. */
	CIRCLE("Круги", 0xFF3D5A, "block.enchantment_table.use", () -> ParticleTypes.ENCHANT);

	public final String ru;
	public final int color;
	private final String soundPath;
	private final Supplier<ParticleEffect> particle;

	School(String ru, int color, String soundPath, Supplier<ParticleEffect> particle) {
		this.ru = ru;
		this.color = color;
		this.soundPath = soundPath;
		this.particle = particle;
	}

	/** Звук каста школы (ищется по id в реестре, чтобы не зависеть от типов констант). */
	public SoundEvent sound() { return Fx.snd(soundPath); }
	public ParticleEffect particle() { return particle.get(); }
	public String key() { return name().toLowerCase(); }
	public String masteryId() { return key() + "_mastery"; }
}
