package com.arcanum.magic;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public final class Spells {
	public static final List<Spell> ALL = new ArrayList<>();
	public static final Map<String, Spell> BY_ID = new LinkedHashMap<>();

	public static List<Spell> of(School s) {
		List<Spell> out = new ArrayList<>();
		for (Spell sp : ALL) if (sp.school() == s) out.add(sp);
		return out;
	}

	private static void add(String id, School s, int idx, String name, String desc, int mana, int cd, Spell.Cast fn) {
		Spell sp = new Spell(id, s, idx, name, desc, mana, cd, fn);
		ALL.add(sp);
		BY_ID.put(id, sp);
	}

	static {
		add("water_bolt", School.WATER, 0, "Водяная стрела", "Струя воды: урон и замедление. С ур.3 пробивает всех, ур.4 — отбрасывает.", 6, 15, Spells::waterBolt);
		add("healing_rain", School.WATER, 1, "Целебный дождь", "Дождь лечит вас и союзников-игроков в области. Ур.4 — регенерация.", 18, 200, Spells::healingRain);
		add("tidal_wave", School.WATER, 2, "Приливная волна", "Волна сбивает врагов конусом перед вами.", 14, 80, Spells::tidalWave);

		add("stone_spike", School.EARTH, 0, "Каменные шипы", "Ряд шипов из земли вперёд. Ур.4 — оглушают.", 8, 40, Spells::stoneSpike);
		add("earthquake", School.EARTH, 1, "Землетрясение", "Ударная волна вокруг вас подбрасывает и замедляет врагов.", 20, 140, Spells::earthquake);
		add("stone_skin", School.EARTH, 2, "Каменная кожа", "Сопротивление урону и поглощение на время.", 16, 400, Spells::stoneSkin);

		add("fireball", School.FIRE, 0, "Огненный шар", "Взрыв огня в точке прицела (блоки не ломает).", 9, 30, Spells::fireball);
		add("flame_ring", School.FIRE, 1, "Огненное кольцо", "Кольцо пламени вокруг вас поджигает и отталкивает. Ур.3+ — второй импульс.", 18, 100, Spells::flameRing);
		add("meteor", School.FIRE, 2, "Метеор", "Через секунду на цель падает метеор с огромным уроном по области.", 35, 300, Spells::meteor);

		add("gust", School.AIR, 0, "Порыв ветра", "Мощный поток отбрасывает врагов конусом.", 6, 40, Spells::gust);
		add("wind_dash", School.AIR, 1, "Рывок ветра", "Быстрый рывок вперёд, сбивающий врагов на пути.", 10, 60, Spells::windDash);
		add("tornado", School.AIR, 2, "Торнадо", "Вихрь подхватывает и бьёт врагов в точке прицела.", 28, 240, Spells::tornado);

		add("shadow_bolt", School.DARK, 0, "Теневой разряд", "Тёмный луч: урон, иссушение и слабость. Ур.3+ — пробивает.", 8, 25, Spells::shadowBolt);
		add("life_drain", School.DARK, 1, "Похищение жизни", "Высасывает здоровье у врагов вокруг и лечит вас.", 16, 120, Spells::lifeDrain);
		add("shadow_step", School.DARK, 2, "Теневой шаг", "Телепорт по линии взгляда; ослепляет врагов у точки старта.", 14, 100, Spells::shadowStep);

		add("light_beam", School.LIGHT, 0, "Луч света", "Пронзает всех на линии. Нежить получает двойной урон.", 8, 40, Spells::lightBeam);
		add("healing_light", School.LIGHT, 1, "Исцеляющий свет", "Лечит и очищает от вредных эффектов вас и союзников, жжёт нежить.", 20, 160, Spells::healingLight);
		add("sky_pillar", School.LIGHT, 2, "Небесный столб", "Через секунду на цель обрушивается столб света.", 26, 200, Spells::skyPillar);

		add("lightning_strike", School.LIGHTNING, 0, "Молния", "Удар молнии в точку прицела (без пожара).", 10, 60, Spells::lightningStrike);
		add("chain_lightning", School.LIGHTNING, 1, "Цепная молния", "Перескакивает между врагами; чем выше уровень, тем длиннее цепь.", 14, 50, Spells::chainLightning);
		add("thunderstorm", School.LIGHTNING, 2, "Грозовой шторм", "Серия молний в области вокруг точки прицела.", 40, 360, Spells::thunderstorm);
		for (School sc : School.values()) {
			String[][] t = SpellTable.of(sc);
			for (int i = 0; i < t.length; i++) {
				Spell sp = SpellGen.build(sc, 3 + i, t[i][0], t[i][1]);
				ALL.add(sp);
				BY_ID.put(sp.id(), sp);
			}
		}
	}

	// ---------- ВОДА ----------
	private static void waterBolt(Ctx c) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c), e = Fx.blockEnd(c, s, d, 28);
		Vec3d from = s.add(d.multiply(0.8)).subtract(0, 0.2, 0);
		Fx.beam(c.w, Fx.dust(0x3FA7FF, 1.3f), from, e, 0.35);
		Fx.beam(c.w, ParticleTypes.BUBBLE, from, e, 0.9);
		for (LivingEntity t : Fx.line(c, s, e, 1.2, c.lvl >= 3)) {
			Fx.hurt(c, t, c.dmg(6));
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40 + 20 * c.lvl, 1), c.p);
			t.extinguish();
			if (c.empowered()) Fx.push(t, d.multiply(0.8));
			Fx.particles(c.w, ParticleTypes.SPLASH, t.getPos().add(0, t.getHeight() / 2, 0), 20, 0.3, 0.1);
		}
		Fx.particles(c.w, ParticleTypes.SPLASH, e, 25, 0.3, 0.2);
		Fx.sound(c.w, c.p.getPos(), "entity.player.splash.high_speed", 0.8f, 1.2f);
	}

	private static void healingRain(Ctx c) {
		Vec3d center = c.p.getPos();
		double r = 4 + c.lvl;
		Fx.sound(c.w, center, "weather.rain", 1.0f, 1.0f);
		Tasks.repeat(10, 10, k -> {
			if (!c.live()) return;
			for (int i = 0; i < 30; i++) {
				double a = c.w.random.nextDouble() * Math.PI * 2, rr = Math.sqrt(c.w.random.nextDouble()) * r;
				Vec3d p = center.add(Math.cos(a) * rr, 3.0, Math.sin(a) * rr);
				c.w.spawnParticles(ParticleTypes.FALLING_WATER, p.x, p.y, p.z, 1, 0.1, 0.2, 0.1, 0);
				c.w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, p.x, center.y + 0.5, p.z, 1, 0.1, 0.3, 0.1, 0);
			}
			Fx.ring(c.w, Fx.dust(0x3FA7FF, 1.0f), center.add(0, 0.1, 0), r, 36);
			for (ServerPlayerEntity pl : c.w.getPlayers(x -> x.squaredDistanceTo(center) <= r * r)) {
				pl.heal((float) ((0.6 + 0.25 * c.lvl) * c.mul));
				pl.extinguish();
			}
		});
		if (c.empowered()) c.p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 120, 1));
	}

	private static void tidalWave(Ctx c) {
		Vec3d o = c.p.getPos(), dir = Fx.flat(Fx.look(c));
		double len = 8 + 2 * c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, o, len)) {
			if (!Fx.inCone(o, dir, t.getPos(), len, Math.toRadians(40))) continue;
			Fx.hurt(c, t, c.dmg(7));
			Fx.push(t, dir.multiply(1.4).add(0, 0.35, 0));
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1), c.p);
		}
		Vec3d side = new Vec3d(-dir.z, 0, dir.x);
		Tasks.repeat(8, 2, k -> {
			double dist = 1 + k * len / 8;
			Vec3d center = o.add(dir.multiply(dist)).add(0, 0.3, 0);
			double half = dist * Math.tan(Math.toRadians(40));
			for (int i = -6; i <= 6; i++) {
				Vec3d p = center.add(side.multiply(half * i / 6.0));
				Fx.particles(c.w, ParticleTypes.SPLASH, p, 4, 0.25, 0.1);
				Fx.particles(c.w, ParticleTypes.BUBBLE_POP, p.add(0, 0.5, 0), 1, 0.2, 0.05);
			}
		});
		Fx.sound(c.w, o, "entity.player.splash.high_speed", 1.0f, 0.7f);
	}

	// ---------- ЗЕМЛЯ ----------
	private static void stoneSpike(Ctx c) {
		Vec3d o = c.p.getPos(), dir = Fx.flat(Fx.look(c));
		int n = 5 + 2 * c.lvl;
		Set<LivingEntity> hit = new HashSet<>();
		BlockStateParticleEffect rock = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.DRIPSTONE_BLOCK.getDefaultState());
		for (int i = 1; i <= n; i++) {
			final int k = i;
			Tasks.later(i * 2, () -> {
				Vec3d g = Fx.ground(c.w, o.add(dir.multiply(k * 1.3)));
				for (int j = 0; j <= 6; j++) c.w.spawnParticles(rock, g.x, g.y + j * 0.3, g.z, 6, 0.2, 0.1, 0.2, 0.05);
				Fx.sound(c.w, g, "block.pointed_dripstone.land", 0.8f, 0.8f + k * 0.03f);
				for (LivingEntity t : Fx.enemiesNear(c, g.add(0, 1, 0), 1.6)) {
					if (!hit.add(t)) continue;
					Fx.hurt(c, t, c.dmg(6));
					Fx.push(t, new Vec3d(0, 0.7, 0));
					if (c.empowered()) t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 3), c.p);
				}
			});
		}
	}

	private static void earthquake(Ctx c) {
		Vec3d o = c.p.getPos();
		double r = 6 + c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			Fx.hurt(c, t, c.dmg(8));
			Fx.push(t, new Vec3d(0, 0.6, 0));
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 2), c.p);
		}
		BlockStateParticleEffect rock = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
		Tasks.repeat(8, 2, k -> {
			double rr = r * (k + 1) / 8.0;
			Fx.ring(c.w, rock, o.add(0, 0.2, 0), rr, Math.max(8, (int) (rr * 8)));
			if (k % 2 == 0) Fx.sound(c.w, o, "block.stone.break", 1.0f, 0.5f);
		});
	}

	private static void stoneSkin(Ctx c) {
		int dur = 200 + 60 * c.lvl;
		c.p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, dur, c.lvl >= 3 ? 2 : 1));
		c.p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, dur, c.lvl - 1));
		if (c.empowered()) c.p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
		BlockStateParticleEffect rock = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.STONE.getDefaultState());
		Tasks.repeat(6, 2, k -> Fx.particles(c.w, rock, c.p.getPos().add(0, 1, 0), 25, 0.5, 0.1));
		Fx.sound(c.w, c.p.getPos(), "block.stone.place", 1.0f, 0.6f);
	}

	// ---------- ОГОНЬ ----------
	private static void fireball(Ctx c) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c), end = Fx.aim(c, 36);
		Vec3d from = s.add(d.multiply(0.8));
		Fx.beam(c.w, ParticleTypes.FLAME, from, end, 0.5);
		Fx.beam(c.w, ParticleTypes.SMOKE, from, end, 1.0);
		double r = 3 + 0.5 * c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, end, r)) {
			Fx.hurt(c, t, c.dmg(9));
			t.setOnFireFor(4 + 2 * c.lvl);
			Fx.push(t, t.getPos().subtract(end).normalize().multiply(0.5).add(0, 0.25, 0));
		}
		Fx.particles(c.w, ParticleTypes.EXPLOSION, end, 1, 0, 0);
		Fx.particles(c.w, ParticleTypes.FLAME, end, 40, 0.8, 0.15);
		Fx.particles(c.w, ParticleTypes.LAVA, end, 10, 0.6, 0);
		if (c.empowered()) Fx.ring(c.w, ParticleTypes.FLAME, end.add(0, 0.3, 0), r, 40);
		Fx.sound(c.w, c.p.getPos(), "item.firecharge.use", 1.0f, 0.9f);
		Fx.sound(c.w, end, "entity.generic.explode", 1.0f, 1.1f);
	}

	private static void flameRing(Ctx c) {
		Vec3d o = c.p.getPos();
		double r = 4 + c.lvl;
		pulseFire(c, o, r, 5);
		if (c.lvl >= 3) Tasks.later(12, () -> { if (c.live()) pulseFire(c, c.p.getPos(), r, 4); });
		Fx.sound(c.w, o, "item.firecharge.use", 1.0f, 0.7f);
	}

	private static void pulseFire(Ctx c, Vec3d o, double r, double base) {
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			Fx.hurt(c, t, c.dmg(base));
			t.setOnFireFor(5);
			Fx.push(t, t.getPos().subtract(o).normalize().multiply(1.0).add(0, 0.3, 0));
		}
		Tasks.repeat(10, 1, k -> {
			double rr = 1 + (r - 1) * k / 9.0;
			Fx.ring(c.w, ParticleTypes.FLAME, o.add(0, 0.3, 0), rr, (int) (rr * 10));
			Fx.ring(c.w, ParticleTypes.SMOKE, o.add(0, 0.9, 0), rr, (int) (rr * 5));
		});
	}

	private static void meteor(Ctx c) {
		Vec3d g = Fx.ground(c.w, Fx.aim(c, 40));
		double r = 5 + c.lvl;
		Fx.sound(c.w, c.p.getPos(), "entity.blaze.shoot", 1.0f, 0.6f);
		Tasks.repeat(4, 5, k -> Fx.ring(c.w, ParticleTypes.FLAME, g.add(0, 0.2, 0), r * (0.4 + 0.2 * k), 30));
		Tasks.repeat(10, 2, k -> {
			Vec3d p = g.add(0, 22 - k * 2.2, 0);
			Fx.particles(c.w, ParticleTypes.FLAME, p, 15, 0.4, 0.02);
			Fx.particles(c.w, ParticleTypes.LARGE_SMOKE, p, 6, 0.4, 0.02);
			Fx.particles(c.w, ParticleTypes.LAVA, p, 3, 0.3, 0);
		});
		Tasks.later(22, () -> {
			for (LivingEntity t : Fx.enemiesNear(c, g, r)) {
				Fx.hurt(c, t, c.dmg(14));
				t.setOnFireFor(8);
				Fx.push(t, t.getPos().subtract(g).normalize().multiply(0.9).add(0, 0.5, 0));
			}
			Fx.particles(c.w, ParticleTypes.EXPLOSION_EMITTER, g, 1, 0, 0);
			Fx.particles(c.w, ParticleTypes.FLAME, g.add(0, 0.5, 0), 80, r * 0.4, 0.2);
			Fx.sound(c.w, g, "entity.generic.explode", 2.0f, 0.8f);
		});
	}

	// ---------- ВОЗДУХ ----------
	private static void gust(Ctx c) {
		Vec3d o = c.p.getPos(), look = Fx.look(c), f = Fx.flat(look);
		double len = 7 + c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, o, len)) {
			if (!Fx.inCone(o, f, t.getPos(), len, Math.toRadians(45))) continue;
			Fx.hurt(c, t, c.dmg(4));
			Fx.push(t, f.multiply(1.5 + 0.2 * c.lvl).add(0, 0.4, 0));
		}
		Vec3d side = new Vec3d(-f.z, 0, f.x);
		Tasks.repeat(6, 1, k -> {
			double dist = 1 + k * len / 6;
			Vec3d center = o.add(f.multiply(dist)).add(0, 1.0, 0);
			double half = dist * 0.8;
			for (int i = -4; i <= 4; i++) Fx.particles(c.w, ParticleTypes.CLOUD, center.add(side.multiply(half * i / 4.0)), 2, 0.2, 0.05);
		});
		Fx.sound(c.w, o, "entity.breeze.shoot", 1.0f, 1.0f);
	}

	private static void windDash(Ctx c) {
		Vec3d f = Fx.flat(Fx.look(c));
		double sp = 1.5 + 0.3 * c.lvl;
		c.p.setVelocity(f.x * sp, 0.25, f.z * sp);
		c.p.velocityModified = true;
		c.p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(c.p));
		c.p.fallDistance = 0;
		Set<LivingEntity> hit = new HashSet<>();
		Tasks.repeat(8, 1, k -> {
			if (!c.live()) return;
			Vec3d p = c.p.getPos().add(0, 1, 0);
			Fx.particles(c.w, ParticleTypes.CLOUD, p, 8, 0.3, 0.02);
			c.p.fallDistance = 0;
			for (LivingEntity t : Fx.enemiesNear(c, p, 2.0)) {
				if (!hit.add(t)) continue;
				Fx.hurt(c, t, c.dmg(5));
				Fx.push(t, f.add(0, 0.4, 0));
			}
		});
		Fx.sound(c.w, c.p.getPos(), "entity.breeze.shoot", 1.0f, 1.5f);
	}

	private static void tornado(Ctx c) {
		Vec3d center = Fx.ground(c.w, Fx.aim(c, 28));
		double r = 3 + 0.5 * c.lvl;
		int steps = 12 + 4 * c.lvl;
		Fx.sound(c.w, center, "entity.breeze.shoot", 1.0f, 0.5f);
		Tasks.repeat(steps, 4, k -> {
			for (int i = 0; i < 14; i++) {
				double a = k * 0.6 + i * 0.45, h = i * 0.4, rr = 0.5 + h * 0.35;
				Fx.particles(c.w, ParticleTypes.CLOUD, center.add(Math.cos(a) * rr, h, Math.sin(a) * rr), 1, 0, 0);
			}
			for (LivingEntity t : Fx.enemiesNear(c, center.add(0, 2, 0), r)) {
				Vec3d to = center.subtract(t.getPos());
				Vec3d swirl = new Vec3d(-to.z, 0, to.x).normalize().multiply(0.25);
				t.setVelocity(t.getVelocity().multiply(0.4).add(swirl.x + to.x * 0.05, 0.42, swirl.z + to.z * 0.05));
				t.velocityModified = true;
				if (k % 3 == 0) Fx.hurt(c, t, c.dmg(1.5));
			}
		});
	}

	// ---------- ТЬМА ----------
	private static void shadowBolt(Ctx c) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c), e = Fx.blockEnd(c, s, d, 26);
		Vec3d from = s.add(d.multiply(0.8)).subtract(0, 0.2, 0);
		Fx.beam(c.w, ParticleTypes.SQUID_INK, from, e, 0.5);
		Fx.beam(c.w, Fx.dust(0x8B3CC4, 1.2f), from, e, 0.4);
		for (LivingEntity t : Fx.line(c, s, e, 1.2, c.lvl >= 3)) {
			Fx.hurt(c, t, c.dmg(8));
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60 + 20 * c.lvl, c.lvl >= 3 ? 1 : 0), c.p);
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 100, 0), c.p);
			Fx.particles(c.w, ParticleTypes.SOUL, t.getPos().add(0, t.getHeight() / 2, 0), 10, 0.3, 0.05);
		}
		Fx.sound(c.w, c.p.getPos(), "entity.wither.shoot", 0.7f, 1.4f);
	}

	private static void lifeDrain(Ctx c) {
		Vec3d o = c.p.getPos();
		double r = 5 + c.lvl, total = 0;
		int n = 0;
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			if (n++ >= 3 + c.lvl) break;
			double dm = c.dmg(4);
			Fx.hurt(c, t, dm);
			total += dm;
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0), c.p);
			Fx.beam(c.w, Fx.dust(0x8B3CC4, 1.0f), t.getPos().add(0, t.getHeight() / 2, 0), c.p.getEyePos().subtract(0, 0.4, 0), 0.5);
		}
		if (total > 0) c.p.heal((float) (total * (c.empowered() ? 0.7 : 0.4)));
		Fx.ring(c.w, ParticleTypes.SQUID_INK, o.add(0, 0.2, 0), r, 40);
		Fx.sound(c.w, o, "entity.wither.ambient", 0.6f, 1.8f);
	}

	private static void shadowStep(Ctx c) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c);
		double range = 8 + 2 * c.lvl;
		Vec3d end = Fx.blockEnd(c, s, d, range);
		double dist = s.distanceTo(end);
		boolean hitBlock = dist < range - 0.01;
		Vec3d origin = c.p.getPos(), dest = null;
		for (double back = hitBlock ? 0.6 : 0.0; back <= dist; back += 0.5) {
			Vec3d eye = s.add(d.multiply(dist - back));
			Vec3d feet = eye.subtract(0, 1.62, 0);
			Box box = c.p.getBoundingBox().offset(feet.subtract(origin));
			if (c.w.isSpaceEmpty(c.p, box)) { dest = feet; break; }
		}
		if (dest == null) {
			c.p.sendMessage(net.minecraft.text.Text.literal("Нет места для шага"), true);
			return;
		}
		for (LivingEntity t : Fx.enemiesNear(c, origin, 5)) {
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40 + 10 * c.lvl, 0), c.p);
			if (c.empowered()) Fx.hurt(c, t, c.dmg(8));
		}
		Fx.particles(c.w, ParticleTypes.PORTAL, origin.add(0, 1, 0), 40, 0.4, 0.5);
		Fx.particles(c.w, ParticleTypes.SQUID_INK, origin.add(0, 1, 0), 20, 0.4, 0.05);
		Fx.sound(c.w, origin, "entity.enderman.teleport", 1.0f, 0.8f);
		c.p.networkHandler.requestTeleport(dest.x, dest.y, dest.z, c.p.getYaw(), c.p.getPitch());
		c.p.fallDistance = 0;
		Fx.particles(c.w, ParticleTypes.PORTAL, dest.add(0, 1, 0), 40, 0.4, 0.5);
		Fx.sound(c.w, dest, "entity.enderman.teleport", 1.0f, 1.2f);
	}

	// ---------- СВЕТ ----------
	private static void lightBeam(Ctx c) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c), e = Fx.blockEnd(c, s, d, 32);
		Vec3d from = s.add(d.multiply(0.8)).subtract(0, 0.2, 0);
		Fx.beam(c.w, ParticleTypes.END_ROD, from, e, 0.4);
		Fx.beam(c.w, Fx.dust(0xFFE680, 1.2f), from, e, 0.5);
		for (LivingEntity t : Fx.line(c, s, e, 1.3, true)) {
			double dm = c.dmg(7);
			boolean und = Fx.isUndead(t);
			if (und) dm *= 2;
			Fx.hurt(c, t, dm);
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0), c.p);
			if (und && c.empowered()) t.setOnFireFor(4);
		}
		Fx.particles(c.w, ParticleTypes.END_ROD, e, 20, 0.3, 0.15);
		Fx.sound(c.w, c.p.getPos(), "entity.evoker.cast_spell", 1.0f, 1.4f);
		Fx.sound(c.w, c.p.getPos(), "block.amethyst_block.chime", 1.0f, 1.2f);
	}

	private static void cleanse(ServerPlayerEntity pl) {
		for (StatusEffectInstance inst : new ArrayList<>(pl.getStatusEffects())) {
			if (inst.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) pl.removeStatusEffect(inst.getEffectType());
		}
	}

	private static void healingLight(Ctx c) {
		Vec3d o = c.p.getPos();
		double r = 4 + c.lvl;
		float heal = (float) ((5 + 2.5 * c.lvl) * c.mul);
		for (ServerPlayerEntity pl : c.w.getPlayers(x -> x.squaredDistanceTo(o) <= r * r)) {
			pl.heal(heal);
			cleanse(pl);
		}
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			if (!Fx.isUndead(t)) continue;
			Fx.hurt(c, t, c.dmg(6));
			t.setOnFireFor(3);
		}
		Tasks.repeat(10, 1, k -> Fx.ring(c.w, ParticleTypes.END_ROD, o.add(0, k * 0.2, 0), 1 + (r - 1) * k / 9.0, 24));
		Fx.sound(c.w, o, "block.amethyst_block.resonate", 1.0f, 1.2f);
		Fx.sound(c.w, o, "entity.player.levelup", 0.6f, 1.4f);
	}

	private static void skyPillar(Ctx c) {
		Vec3d g = Fx.ground(c.w, Fx.aim(c, 36));
		double r = 2.5 + 0.5 * c.lvl;
		Tasks.repeat(4, 5, k -> Fx.ring(c.w, Fx.dust(0xFFE680, 1.4f), g.add(0, 0.15, 0), r * (1 - 0.15 * k), 24));
		Fx.sound(c.w, g, "block.beacon.activate", 1.0f, 1.5f);
		Tasks.later(22, () -> {
			for (int y = 0; y < 30; y++) c.w.spawnParticles(ParticleTypes.END_ROD, g.x, g.y + y, g.z, 4, 0.25 * (r / 3), 0.3, 0.25 * (r / 3), 0.02);
			Fx.ring(c.w, ParticleTypes.END_ROD, g.add(0, 0.2, 0), r, 40);
			for (LivingEntity t : Fx.enemiesNear(c, g, r)) {
				double dm = c.dmg(12);
				if (Fx.isUndead(t)) dm *= 1.5;
				Fx.hurt(c, t, dm);
				t.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0), c.p);
			}
			Fx.sound(c.w, g, "block.beacon.power_select", 1.5f, 1.3f);
		});
	}

	// ---------- ЭЛЕКТРИЧЕСТВО ----------
	private static void strike(Ctx c, Vec3d p, double radius, double dmg) {
		Vec3d g = Fx.ground(c.w, p);
		LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(c.w);
		if (bolt != null) {
			bolt.refreshPositionAfterTeleport(g.x, g.y, g.z);
			bolt.setCosmetic(true);
			c.w.spawnEntity(bolt);
		}
		for (LivingEntity t : Fx.enemiesNear(c, p, radius)) {
			Fx.hurt(c, t, dmg);
			t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 2), c.p);
		}
		Fx.particles(c.w, ParticleTypes.ELECTRIC_SPARK, g.add(0, 0.5, 0), 30, 0.6, 0.3);
	}

	private static void lightningStrike(Ctx c) {
		strike(c, Fx.aim(c, 40), 2.0 + 0.5 * c.lvl, c.dmg(12));
	}

	private static void chainLightning(Ctx c) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c), end = Fx.blockEnd(c, s, d, 26);
		LivingEntity first = null;
		List<LivingEntity> hit = Fx.line(c, s, end, 2.0, false);
		if (!hit.isEmpty()) first = hit.get(0);
		if (first == null) {
			double best = Double.MAX_VALUE;
			for (LivingEntity e : Fx.enemiesNear(c, end, 8)) {
				double dd = e.squaredDistanceTo(end);
				if (dd < best) { best = dd; first = e; }
			}
		}
		Vec3d from = s.subtract(0, 0.3, 0);
		if (first == null) {
			Fx.beam(c.w, ParticleTypes.ELECTRIC_SPARK, from, end, 0.4);
			Fx.sound(c.w, c.p.getPos(), "entity.lightning_bolt.impact", 0.5f, 2.0f);
			return;
		}
		chain(c, from, first, new HashSet<>(), 3 + c.lvl, c.dmg(7));
	}

	private static void chain(Ctx c, Vec3d from, LivingEntity t, Set<LivingEntity> done, int left, double dmg) {
		if (left <= 0 || t == null || !t.isAlive()) return;
		done.add(t);
		Vec3d to = t.getPos().add(0, t.getHeight() * 0.5, 0);
		Fx.beam(c.w, ParticleTypes.ELECTRIC_SPARK, from, to, 0.3);
		Fx.beam(c.w, Fx.dust(0xFFF23A, 1.0f), from, to, 0.6);
		Fx.hurt(c, t, dmg);
		if (c.empowered()) t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 4), c.p);
		Fx.sound(c.w, to, "entity.lightning_bolt.impact", 0.5f, 1.6f);
		LivingEntity next = null;
		double best = 36;
		for (LivingEntity e : Fx.enemiesNear(c, to, 6.0)) {
			if (done.contains(e)) continue;
			double dd = e.squaredDistanceTo(to);
			if (dd < best) { best = dd; next = e; }
		}
		final LivingEntity n = next;
		if (n != null) Tasks.later(3, () -> chain(c, to, n, done, left - 1, dmg * 0.85));
	}

	private static void thunderstorm(Ctx c) {
		Vec3d center = Fx.aim(c, 30);
		double r = 6 + c.lvl;
		int n = 6 + 3 * c.lvl;
		Fx.sound(c.w, center, "entity.lightning_bolt.thunder", 1.0f, 0.8f);
		Tasks.repeat(n, 6, k -> {
			double a = c.w.random.nextDouble() * Math.PI * 2, rr = Math.sqrt(c.w.random.nextDouble()) * r;
			strike(c, center.add(Math.cos(a) * rr, 0, Math.sin(a) * rr), 2.2, c.dmg(9));
		});
	}

	public static void init() {}
}
