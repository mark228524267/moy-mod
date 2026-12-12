package com.arcanum.magic;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Параметрические заклинания: 18 архетипов × школа × номер (сила растёт с рядом дерева). */
final class SpellGen {
	record P(School sc, int tier, double dmg, double r, int n, String eff, String b1, String b2) {
		ParticleEffect main() { return sc.particle(); }
	}

	private static final Map<String, String> RU = new HashMap<>();
	static {
		String[] k = {"slowness", "замедление", "mining_fatigue", "усталость", "weakness", "слабость", "levitation", "левитация",
				"nausea", "тошнота", "wither", "иссушение", "blindness", "слепота", "hunger", "голод", "glowing", "свечение", "fire", "поджог",
				"water_breathing", "подводное дыхание", "dolphins_grace", "грация дельфина", "regeneration", "регенерация",
				"absorption", "поглощение", "resistance", "сопротивление", "strength", "сила", "slow_falling", "плавное падение",
				"fire_resistance", "огнестойкость", "speed", "скорость", "haste", "спешка", "jump_boost", "прыгучесть",
				"invisibility", "невидимость", "night_vision", "ночное зрение"};
		for (int i = 0; i < k.length; i += 2) RU.put(k[i], k[i + 1]);
	}

	private static String[] deb(School s) {
		return switch (s) {
			case WATER -> new String[]{"slowness", "mining_fatigue", "weakness"};
			case EARTH -> new String[]{"slowness", "weakness", "mining_fatigue"};
			case FIRE -> new String[]{"fire", "fire", "weakness"};
			case AIR -> new String[]{"levitation", "nausea", "slowness"};
			case DARK -> new String[]{"wither", "blindness", "weakness", "hunger"};
			case LIGHT -> new String[]{"glowing", "weakness", "slowness"};
			case LIGHTNING -> new String[]{"slowness", "nausea", "weakness"};
			case CIRCLE -> new String[]{"wither", "weakness", "slowness", "blindness"};
		};
	}

	private static String[] buff(School s) {
		return switch (s) {
			case WATER -> new String[]{"water_breathing", "dolphins_grace", "regeneration", "absorption"};
			case EARTH -> new String[]{"resistance", "absorption", "strength", "slow_falling"};
			case FIRE -> new String[]{"strength", "fire_resistance", "speed", "haste"};
			case AIR -> new String[]{"speed", "jump_boost", "slow_falling", "invisibility"};
			case DARK -> new String[]{"invisibility", "night_vision", "strength", "resistance"};
			case LIGHT -> new String[]{"regeneration", "night_vision", "absorption", "haste"};
			case LIGHTNING -> new String[]{"speed", "haste", "strength", "jump_boost"};
			case CIRCLE -> new String[]{"strength", "resistance", "regeneration", "speed"};
		};
	}

	/** {мана, перезарядка(тики), урон, радиус, количество} */
	private static double[] base(String a) {
		return switch (a) {
			case "BEAM" -> new double[]{8, 20, 6, 0, 0};
			case "VOLLEY" -> new double[]{12, 40, 4, 0, 3};
			case "NOVA" -> new double[]{14, 70, 6, 5, 0};
			case "CONE" -> new double[]{10, 50, 6, 7, 0};
			case "BLAST" -> new double[]{12, 40, 8, 3, 0};
			case "STRIKE" -> new double[]{20, 120, 14, 3.5, 0};
			case "RAIN" -> new double[]{24, 220, 5, 7, 8};
			case "FIELD" -> new double[]{20, 180, 2.5, 4, 0};
			case "CHAIN" -> new double[]{14, 50, 6, 6, 3};
			case "DASH" -> new double[]{8, 60, 5, 0, 0};
			case "BUFF" -> new double[]{16, 400, 0, 0, 0};
			case "HEAL" -> new double[]{18, 160, 0, 5, 0};
			case "DRAIN" -> new double[]{14, 100, 3.5, 5, 3};
			case "BLINK" -> new double[]{12, 90, 0, 8, 0};
			case "DEBUFF" -> new double[]{12, 100, 2, 6, 0};
			case "ORB" -> new double[]{12, 50, 9, 3, 0};
			case "PULL" -> new double[]{16, 140, 6, 5, 0};
			case "LAUNCH" -> new double[]{12, 90, 5, 4, 0};
			case "WALL" -> new double[]{16, 160, 0, 3, 0};
			default -> new double[]{10, 60, 5, 4, 0};
		};
	}

	private static String descOf(String a) {
		return switch (a) {
			case "BEAM" -> "Луч бьёт врагов на линии (с 3-го ряда и 3-го уровня пробивает всех).";
			case "VOLLEY" -> "Веер снарядов перед вами; с уровнем их больше.";
			case "NOVA" -> "Кольцо энергии вокруг вас отталкивает и ранит врагов.";
			case "CONE" -> "Широкая волна перед вами бьёт и отбрасывает врагов.";
			case "BLAST" -> "Взрыв в точке прицела (блоки не ломает).";
			case "STRIKE" -> "Через секунду по цели обрушивается мощный удар.";
			case "RAIN" -> "Серия ударов по области вокруг точки прицела.";
			case "FIELD" -> "Зона на несколько секунд: враги внутри получают урон.";
			case "CHAIN" -> "Разряд перескакивает между врагами.";
			case "DASH" -> "Рывок вперёд, сбивающий врагов на пути.";
			case "BUFF" -> "Усиливает вас несколькими эффектами.";
			case "HEAL" -> "Лечит вас и игроков рядом, очищает вредные эффекты.";
			case "DRAIN" -> "Крадёт здоровье у врагов вокруг и лечит вас.";
			case "BLINK" -> "Короткая телепортация по линии взгляда.";
			case "DEBUFF" -> "Накладывает ослабление на всех врагов рядом.";
			case "ORB" -> "Медленный шар летит вперёд и взрывается при столкновении.";
			case "PULL" -> "Втягивает врагов в точку прицела и бьёт их.";
			case "LAUNCH" -> "Подбрасывает врагов вверх.";
			case "WALL" -> "Поднимает стену из камня перед вами: преграда для врагов, исчезает через время.";
			default -> "";
		};
	}

	static Spell build(School sc, int idx, String name, String arch) {
		// заклинания кругов считаются как «ряды 10–19»: даже первое сильнее самого высокого заклинания обычной школы
		int tier = idx / 5 + (sc == School.CIRCLE ? 10 : 0);
		double[] b = base(arch);
		double dmg = b[2] * (1 + 0.22 * tier), r = b[3] + 0.3 * tier;
		int n = (int) b[4] + tier / 3;
		String[] d = deb(sc), bf = buff(sc);
		P p = new P(sc, tier, dmg, r, n, d[idx % d.length], bf[idx % bf.length], bf[(idx + 1) % bf.length]);
		int mana = (int) Math.round(b[0] * (1 + 0.30 * tier));
		int cd = (int) Math.round(b[1] * (1 + 0.05 * tier));
		boolean fx = !arch.equals("WALL") && !arch.equals("BUFF") && !arch.equals("HEAL") && !arch.equals("BLINK") && !arch.equals("DASH");
		String desc = descOf(arch) + (fx && !arch.equals("DRAIN") && !arch.equals("LAUNCH")
				? " Эффект: " + RU.getOrDefault(p.eff, p.eff) + "." : "");
		if (arch.equals("BUFF")) desc += " (" + RU.getOrDefault(p.b1, p.b1) + ", " + RU.getOrDefault(p.b2, p.b2) + ")";
		String id = sc.key() + "_" + String.format("%02d", idx);
		return new Spell(id, sc, idx, name, desc, mana, cd, c -> run(arch, c, p));
	}

	private static void run(String arch, Ctx c, P p) {
		switch (arch) {
			case "BEAM" -> beam(c, p);
			case "VOLLEY" -> volley(c, p);
			case "NOVA" -> nova(c, p);
			case "CONE" -> cone(c, p);
			case "BLAST" -> blast(c, p, Fx.aim(c, 32), p.r + 0.2 * c.lvl, c.dmg(p.dmg));
			case "STRIKE" -> strike(c, p);
			case "RAIN" -> rain(c, p);
			case "FIELD" -> field(c, p);
			case "CHAIN" -> chainStart(c, p);
			case "DASH" -> dash(c, p);
			case "BUFF" -> buffSelf(c, p);
			case "HEAL" -> heal(c, p);
			case "DRAIN" -> drain(c, p);
			case "BLINK" -> blink(c, p);
			case "DEBUFF" -> debuff(c, p);
			case "ORB" -> orb(c, p);
			case "PULL" -> pull(c, p);
			case "LAUNCH" -> launch(c, p);
			case "WALL" -> wall(c, p);
			default -> { }
		}
	}

	private static int dur(Ctx c) { return 60 + 20 * c.lvl; }
	private static int amp(Ctx c) { return c.lvl >= 3 ? 1 : 0; }
	private static void sfx(Ctx c, P p, Vec3d at, float vol) { Fx.sound(c.w, at, p.sc.sound(), vol, 0.9f + p.tier * 0.03f); }
	private static Vec3d mid(LivingEntity t) { return t.getPos().add(0, t.getHeight() / 2, 0); }

	private static void beam(Ctx c, P p) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c), e = Fx.blockEnd(c, s, d, 24 + p.tier);
		Vec3d from = s.add(d.multiply(0.8)).subtract(0, 0.2, 0);
		Fx.beam(c.w, Fx.dust(p.sc.color, 1.2f), from, e, 0.4);
		Fx.beam(c.w, p.main(), from, e, 0.8);
		for (LivingEntity t : Fx.line(c, s, e, 1.2, p.tier >= 3 || c.lvl >= 3)) {
			Fx.hurt(c, t, c.dmg(p.dmg));
			Fx.apply(c, t, p.eff, dur(c), amp(c));
			Fx.particles(c.w, p.main(), mid(t), 12, 0.3, 0.1);
		}
		Fx.particles(c.w, p.main(), e, 15, 0.3, 0.1);
		sfx(c, p, c.p.getPos(), 0.8f);
	}

	private static void volley(Ctx c, P p) {
		int rays = p.n + c.lvl + 1;
		for (int i = 0; i < rays; i++) {
			final double ang = (i - (rays - 1) / 2.0) * 9.0;
			Tasks.later(1 + i, () -> {
				if (!c.live()) return;
				Vec3d s = c.p.getEyePos(), d = Fx.rotY(Fx.look(c), ang), e = Fx.blockEnd(c, s, d, 22);
				Vec3d from = s.add(d.multiply(0.8)).subtract(0, 0.2, 0);
				Fx.beam(c.w, Fx.dust(p.sc.color, 1.0f), from, e, 0.45);
				Fx.beam(c.w, p.main(), from, e, 1.0);
				for (LivingEntity t : Fx.line(c, s, e, 0.9, false)) {
					Fx.hurt(c, t, c.dmg(p.dmg));
					Fx.apply(c, t, p.eff, 40, 0);
				}
				Fx.particles(c.w, p.main(), e, 6, 0.2, 0.05);
			});
		}
		sfx(c, p, c.p.getPos(), 0.8f);
	}

	private static void nova(Ctx c, P p) {
		Vec3d o = c.p.getPos();
		double r = p.r + 0.4 * c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			Fx.hurt(c, t, c.dmg(p.dmg));
			Fx.push(t, t.getPos().subtract(o).normalize().multiply(0.9).add(0, 0.3, 0));
			Fx.apply(c, t, p.eff, dur(c), amp(c));
		}
		Tasks.repeat(8, 1, k -> {
			double rr = r * (k + 1) / 8.0;
			Fx.ring(c.w, p.main(), o.add(0, 0.3, 0), rr, Math.max(10, (int) (rr * 8)));
			Fx.ring(c.w, Fx.dust(p.sc.color, 1.2f), o.add(0, 0.9, 0), rr, Math.max(8, (int) (rr * 5)));
		});
		sfx(c, p, o, 1.0f);
	}

	private static void cone(Ctx c, P p) {
		Vec3d o = c.p.getPos(), dir = Fx.flat(Fx.look(c));
		double len = p.r + 1.5 + c.lvl, half = Math.toRadians(38 + p.tier);
		for (LivingEntity t : Fx.enemiesNear(c, o, len)) {
			if (!Fx.inCone(o, dir, t.getPos(), len, half)) continue;
			Fx.hurt(c, t, c.dmg(p.dmg));
			Fx.push(t, dir.multiply(1.1).add(0, 0.3, 0));
			Fx.apply(c, t, p.eff, dur(c), amp(c));
		}
		Vec3d side = new Vec3d(-dir.z, 0, dir.x);
		Tasks.repeat(7, 1, k -> {
			double dist = 1 + k * len / 7;
			Vec3d center = o.add(dir.multiply(dist)).add(0, 0.9, 0);
			double w = dist * Math.tan(half);
			for (int i = -4; i <= 4; i++) Fx.particles(c.w, p.main(), center.add(side.multiply(w * i / 4.0)), 2, 0.2, 0.05);
		});
		sfx(c, p, o, 1.0f);
	}

	private static void blast(Ctx c, P p, Vec3d at, double r, double dmg) {
		Fx.groundCircle(c, p.sc.color, Fx.ground(c.w, at), Math.max(1.5, r), 3);
		for (LivingEntity t : Fx.enemiesNear(c, at, r)) {
			Fx.hurt(c, t, dmg);
			Fx.push(t, t.getPos().subtract(at).normalize().multiply(0.5).add(0, 0.25, 0));
			Fx.apply(c, t, p.eff, dur(c), amp(c));
		}
		Fx.particles(c.w, ParticleTypes.EXPLOSION, at, 1, 0, 0);
		Fx.particles(c.w, p.main(), at, 40, r * 0.3, 0.15);
		Fx.particles(c.w, Fx.dust(p.sc.color, 1.5f), at, 25, r * 0.3, 0.1);
		Fx.ring(c.w, p.main(), at.add(0, 0.3, 0), r, 30);
		Fx.sound(c.w, at, "entity.generic.explode", 0.9f, 1.2f);
	}

	private static void strike(Ctx c, P p) {
		Vec3d g = Fx.ground(c.w, Fx.aim(c, 36));
		double r = p.r + 0.3 * c.lvl;
		Fx.groundCircle(c, p.sc.color, g, Math.max(2.0, r), 8);
		Tasks.later(22, () -> {
			for (int y = 0; y < 16; y++) c.w.spawnParticles(p.main(), g.x, g.y + y, g.z, 4, 0.3, 0.3, 0.3, 0.02);
			blast(c, p, g.add(0, 0.5, 0), r, c.dmg(p.dmg));
		});
		Fx.sound(c.w, g, "block.beacon.activate", 0.8f, 1.5f);
	}

	private static void rain(Ctx c, P p) {
		Vec3d center = Fx.aim(c, 30);
		Fx.groundCircle(c, p.sc.color, Fx.ground(c.w, center), p.r, 8);
		int hits = 6 + p.n + c.lvl;
		Tasks.repeat(hits, 4, k -> {
			double a = c.w.random.nextDouble() * Math.PI * 2, rr = Math.sqrt(c.w.random.nextDouble()) * p.r;
			Vec3d pt = Fx.ground(c.w, center.add(Math.cos(a) * rr, 0, Math.sin(a) * rr));
			Fx.beam(c.w, p.main(), pt.add(0, 10, 0), pt, 1.0);
			for (LivingEntity t : Fx.enemiesNear(c, pt.add(0, 0.5, 0), 2.2)) {
				Fx.hurt(c, t, c.dmg(p.dmg));
				Fx.apply(c, t, p.eff, 40, 0);
			}
			Fx.particles(c.w, p.main(), pt.add(0, 0.3, 0), 12, 0.4, 0.1);
			Fx.sound(c.w, pt, p.sc.sound(), 0.5f, 1.2f);
		});
	}

	private static void field(Ctx c, P p) {
		Vec3d g = Fx.ground(c.w, Fx.aim(c, 28));
		double r = p.r + 0.3 * c.lvl;
		int pulses = 6 + p.tier / 2 + c.lvl;
		Fx.groundCircle(c, p.sc.color, g, r, pulses * 3);
		Tasks.repeat(pulses, 10, k -> {
			Fx.ring(c.w, p.main(), g.add(0, 0.2, 0), r, Math.max(16, (int) (r * 8)));
			Fx.particles(c.w, Fx.dust(p.sc.color, 1.3f), g.add(0, 0.6, 0), 25, r * 0.5, 0.02);
			for (LivingEntity t : Fx.enemiesNear(c, g.add(0, 1, 0), r)) {
				Fx.hurt(c, t, c.dmg(p.dmg));
				Fx.apply(c, t, p.eff, 30, 0);
			}
		});
		sfx(c, p, g, 0.8f);
	}

	private static void chainStart(Ctx c, P p) {
		Vec3d s = c.p.getEyePos(), end = Fx.blockEnd(c, s, Fx.look(c), 26);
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
		if (first == null) { Fx.beam(c.w, p.main(), s.subtract(0, 0.3, 0), end, 0.5); return; }
		chain(c, p, s.subtract(0, 0.3, 0), first, new HashSet<>(), p.n + c.lvl, c.dmg(p.dmg));
	}

	private static void chain(Ctx c, P p, Vec3d from, LivingEntity t, Set<LivingEntity> done, int left, double dmg) {
		if (left <= 0 || t == null || !t.isAlive()) return;
		done.add(t);
		Vec3d to = mid(t);
		Fx.beam(c.w, p.main(), from, to, 0.35);
		Fx.beam(c.w, Fx.dust(p.sc.color, 1.0f), from, to, 0.6);
		Fx.hurt(c, t, dmg);
		Fx.apply(c, t, p.eff, 40, 0);
		Fx.sound(c.w, to, p.sc.sound(), 0.4f, 1.6f);
		LivingEntity next = null;
		double best = 49;
		for (LivingEntity e : Fx.enemiesNear(c, to, 7.0)) {
			if (done.contains(e)) continue;
			double dd = e.squaredDistanceTo(to);
			if (dd < best) { best = dd; next = e; }
		}
		final LivingEntity n = next;
		if (n != null) Tasks.later(3, () -> chain(c, p, to, n, done, left - 1, dmg * 0.88));
	}

	private static void dash(Ctx c, P p) {
		Vec3d f = Fx.flat(Fx.look(c));
		double sp = Math.min(2.6, 1.4 + 0.12 * p.tier + 0.2 * c.lvl);
		c.p.setVelocity(f.x * sp, 0.2, f.z * sp);
		c.p.velocityModified = true;
		c.p.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(c.p));
		c.p.fallDistance = 0;
		Set<LivingEntity> hit = new HashSet<>();
		Tasks.repeat(8, 1, k -> {
			if (!c.live()) return;
			Vec3d pos = c.p.getPos().add(0, 1, 0);
			Fx.particles(c.w, p.main(), pos, 8, 0.3, 0.02);
			Fx.particles(c.w, Fx.dust(p.sc.color, 1.2f), pos, 5, 0.3, 0.02);
			c.p.fallDistance = 0;
			for (LivingEntity t : Fx.enemiesNear(c, pos, 2.0)) {
				if (!hit.add(t)) continue;
				Fx.hurt(c, t, c.dmg(p.dmg));
				Fx.push(t, f.add(0, 0.4, 0));
				Fx.apply(c, t, p.eff, 40, 0);
			}
		});
		sfx(c, p, c.p.getPos(), 0.9f);
	}

	private static void buffSelf(Ctx c, P p) {
		int d = 200 + 40 * p.tier + 40 * c.lvl;
		Fx.apply(c, c.p, p.b1, d, amp(c));
		Fx.apply(c, c.p, p.b2, d, 0);
		Tasks.repeat(6, 2, k -> Fx.ring(c.w, p.main(), c.p.getPos().add(0, 0.2 + k * 0.35, 0), 1.0, 20));
		sfx(c, p, c.p.getPos(), 0.9f);
	}

	static void cleanse(ServerPlayerEntity pl) {
		for (StatusEffectInstance inst : new ArrayList<>(pl.getStatusEffects())) {
			if (inst.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) pl.removeStatusEffect(inst.getEffectType());
		}
	}

	private static void heal(Ctx c, P p) {
		Vec3d o = c.p.getPos();
		double r = p.r + 0.3 * c.lvl;
		float amount = (float) ((4 + 1.2 * p.tier) * c.mul * (1 + 0.2 * (c.lvl - 1)));
		for (ServerPlayerEntity pl : c.w.getPlayers(x -> x.squaredDistanceTo(o) <= r * r)) {
			pl.heal(amount);
			if (p.tier >= 2) cleanse(pl);
			Fx.particles(c.w, ParticleTypes.HAPPY_VILLAGER, pl.getPos().add(0, 1, 0), 10, 0.4, 0.05);
		}
		Tasks.repeat(8, 1, k -> Fx.ring(c.w, p.main(), o.add(0, k * 0.25, 0), 1 + (r - 1) * k / 7.0, 24));
		sfx(c, p, o, 0.9f);
	}

	private static void drain(Ctx c, P p) {
		Vec3d o = c.p.getPos();
		double r = p.r + 0.3 * c.lvl, total = 0;
		int cnt = 0, max = p.n + c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			if (cnt++ >= max) break;
			double dm = c.dmg(p.dmg);
			Fx.hurt(c, t, dm);
			total += dm;
			Fx.apply(c, t, p.eff, 40, 0);
			Fx.beam(c.w, Fx.dust(p.sc.color, 1.0f), mid(t), c.p.getEyePos().subtract(0, 0.4, 0), 0.5);
		}
		if (total > 0) c.p.heal((float) (total * (c.empowered() ? 0.7 : 0.4)));
		Fx.ring(c.w, p.main(), o.add(0, 0.2, 0), r, 36);
		sfx(c, p, o, 0.8f);
	}

	private static void blink(Ctx c, P p) {
		Vec3d s = c.p.getEyePos(), d = Fx.look(c);
		double range = p.r + 2 * c.lvl;
		Vec3d end = Fx.blockEnd(c, s, d, range);
		double dist = s.distanceTo(end);
		boolean hitBlock = dist < range - 0.01;
		Vec3d origin = c.p.getPos(), dest = null;
		for (double back = hitBlock ? 0.6 : 0.0; back <= dist; back += 0.5) {
			Vec3d feet = s.add(d.multiply(dist - back)).subtract(0, 1.62, 0);
			Box box = c.p.getBoundingBox().offset(feet.subtract(origin));
			if (c.w.isSpaceEmpty(c.p, box)) { dest = feet; break; }
		}
		if (dest == null) { c.p.sendMessage(Text.literal("Нет места для шага"), true); return; }
		Fx.particles(c.w, p.main(), origin.add(0, 1, 0), 30, 0.4, 0.2);
		c.p.networkHandler.requestTeleport(dest.x, dest.y, dest.z, c.p.getYaw(), c.p.getPitch());
		c.p.fallDistance = 0;
		Fx.particles(c.w, p.main(), dest.add(0, 1, 0), 30, 0.4, 0.2);
		Fx.sound(c.w, origin, "entity.enderman.teleport", 0.8f, 1.1f);
	}

	private static void debuff(Ctx c, P p) {
		Vec3d o = c.p.getPos();
		double r = p.r + 0.3 * c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, o, r)) {
			Fx.hurt(c, t, c.dmg(p.dmg));
			Fx.apply(c, t, p.eff, 100 + 20 * p.tier + 20 * c.lvl, amp(c));
			Fx.particles(c.w, p.main(), mid(t), 10, 0.3, 0.05);
		}
		Tasks.repeat(6, 1, k -> Fx.ring(c.w, Fx.dust(p.sc.color, 1.1f), o.add(0, 0.5, 0), r * (k + 1) / 6.0, 24));
		sfx(c, p, o, 0.8f);
	}

	private static void wall(Ctx c, P p) {
		Vec3d f = Fx.flat(Fx.look(c));
		Vec3d side = new Vec3d(-f.z, 0, f.x);
		Vec3d base = c.p.getPos().add(f.multiply(3.0));
		int half = 2 + c.lvl, hgt = 3 + c.lvl / 2;
		net.minecraft.block.BlockState st = (p.sc == School.EARTH ? net.minecraft.block.Blocks.STONE_BRICKS
				: p.sc == School.WATER ? net.minecraft.block.Blocks.PACKED_ICE : p.sc == School.FIRE ? net.minecraft.block.Blocks.MAGMA_BLOCK
				: net.minecraft.block.Blocks.STONE).getDefaultState();
		List<net.minecraft.util.math.BlockPos> placed = new ArrayList<>();
		for (int i = -half; i <= half; i++) {
			Vec3d col = base.add(side.multiply(i));
			net.minecraft.util.math.BlockPos g = net.minecraft.util.math.BlockPos.ofFloored(Fx.ground(c.w, col.add(0, 1, 0)));
			final int delay = Math.abs(i);
			for (int y = 0; y < hgt; y++) {
				final net.minecraft.util.math.BlockPos bp = g.up(y);
				Tasks.later(1 + delay * 2 + y, () -> {
					if (c.w.getBlockState(bp).isAir()) {
						c.w.setBlockState(bp, st);
						placed.add(bp);
						Fx.particles(c.w, ParticleTypes.POOF, Vec3d.ofCenter(bp), 4, 0.3, 0.02);
					}
				});
			}
		}
		Tasks.later(160 + 40 * c.lvl, () -> {
			for (net.minecraft.util.math.BlockPos bp : placed) {
				if (c.w.getBlockState(bp).isOf(st.getBlock())) c.w.setBlockState(bp, net.minecraft.block.Blocks.AIR.getDefaultState());
				Fx.particles(c.w, ParticleTypes.POOF, Vec3d.ofCenter(bp), 3, 0.3, 0.02);
			}
		});
		Fx.sound(c.w, base, "block.stone.place", 1.0f, 0.6f);
	}

	private static void orb(Ctx c, P p) {
		Vec3d d = Fx.look(c);
		final Vec3d[] pos = {c.p.getEyePos().add(d.multiply(1.0)).subtract(0, 0.2, 0)};
		final boolean[] done = {false};
		Tasks.repeat(36, 1, k -> {
			if (done[0]) return;
			Vec3d next = pos[0].add(d.multiply(0.75));
			Vec3d stop = Fx.blockEnd(c, pos[0], d, 0.75);
			boolean block = stop.distanceTo(pos[0]) < 0.74;
			boolean enemy = !Fx.enemiesNear(c, next, 1.3).isEmpty();
			if (block || enemy || k == 35) {
				done[0] = true;
				blast(c, p, block ? stop : next, p.r + 0.2 * c.lvl, c.dmg(p.dmg));
				return;
			}
			pos[0] = next;
			Fx.particles(c.w, p.main(), next, 6, 0.15, 0.02);
			Fx.particles(c.w, Fx.dust(p.sc.color, 2.8f), next, 8, 0.2, 0);
			Fx.particles(c.w, ParticleTypes.END_ROD, next, 2, 0.1, 0.01);
		});
		sfx(c, p, c.p.getPos(), 0.8f);
	}

	private static void pull(Ctx c, P p) {
		Vec3d center = Fx.aim(c, 28);
		double r = p.r + 0.3 * c.lvl;
		Tasks.repeat(8, 2, k -> {
			for (int i = 0; i < 10; i++) {
				double a = k * 0.7 + i * 0.63, rr = r * (1 - k / 9.0);
				Fx.particles(c.w, p.main(), center.add(Math.cos(a) * rr, 0.3 + i * 0.1, Math.sin(a) * rr), 1, 0, 0);
			}
			for (LivingEntity t : Fx.enemiesNear(c, center, r)) {
				Vec3d to = center.subtract(t.getPos());
				Fx.push(t, to.normalize().multiply(0.45));
			}
			if (k == 7) {
				for (LivingEntity t : Fx.enemiesNear(c, center, r * 0.8)) {
					Fx.hurt(c, t, c.dmg(p.dmg));
					Fx.apply(c, t, p.eff, 60, 0);
				}
				Fx.particles(c.w, p.main(), center, 30, 0.5, 0.2);
			}
		});
		sfx(c, p, center, 0.9f);
	}

	private static void launch(Ctx c, P p) {
		Vec3d center = Fx.aim(c, 24);
		double r = p.r + 0.3 * c.lvl;
		for (LivingEntity t : Fx.enemiesNear(c, center, r)) {
			Fx.hurt(c, t, c.dmg(p.dmg));
			Fx.push(t, new Vec3d(0, 1.0 + 0.08 * p.tier + 0.1 * c.lvl, 0));
		}
		Tasks.repeat(6, 1, k -> Fx.particles(c.w, p.main(), center.add(0, k * 0.6, 0), 12, r * 0.4, 0.05));
		Fx.sound(c.w, center, "entity.generic.explode", 0.6f, 1.5f);
	}
}
