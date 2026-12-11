package com.arcanum.magic;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** Контекст каста: кто, где, уровень заклинания (1..4), мощность посоха, множитель мастерства школы. */
public final class Ctx {
	public final ServerPlayerEntity p;
	public final ServerWorld w;
	public final int lvl;
	public final int power;
	public final double mul;

	public Ctx(ServerPlayerEntity p, ServerWorld w, int lvl, int power, double mul) {
		this.p = p;
		this.w = w;
		this.lvl = lvl;
		this.power = power;
		this.mul = mul;
	}

	/** Итоговый урон: база × мастерство × (+22% за каждый уровень) × (+3% за каждую единицу мощности посоха). */
	public double dmg(double base) {
		return base * mul * (1 + 0.22 * (lvl - 1)) * (1 + 0.03 * power);
	}

	/** Усиленная форма (4-й уровень, нужен мощный посох). */
	public boolean empowered() { return lvl >= 4; }

	/** Игрок ещё в игре — можно продолжать отложенные эффекты. */
	public boolean live() { return !p.isRemoved() && p.isAlive(); }
}
