package com.arcanum.magic;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Вспомогательные функции для заклинаний. */
public final class Fx {
	private static final TagKey<EntityType<?>> UNDEAD = TagKey.of(RegistryKeys.ENTITY_TYPE, Identifier.ofVanilla("undead"));

	/** Звук по id из ванильного реестра (например "entity.wither.shoot"); null, если такого нет. */
	public static SoundEvent snd(String path) {
		return Registries.SOUND_EVENT.get(Identifier.ofVanilla(path));
	}

	public static boolean isUndead(LivingEntity e) { return e.getType().isIn(UNDEAD); }

	public static Vec3d look(Ctx c) { return c.p.getRotationVec(1.0f); }

	public static Vec3d flat(Vec3d v) {
		Vec3d f = new Vec3d(v.x, 0, v.z);
		return f.lengthSquared() < 1.0E-6 ? new Vec3d(0, 0, 1) : f.normalize();
	}

	public static DustParticleEffect dust(int rgb, float size) {
		return new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size);
	}

	public static boolean isEnemy(Ctx c, LivingEntity e) {
		if (e == c.p || !e.isAlive() || e.isSpectator()) return false;
		if (e instanceof PlayerEntity || e instanceof ArmorStandEntity || e instanceof VillagerEntity) return false;
		return !(e instanceof TameableEntity t && t.isOwner(c.p));
	}

	public static List<LivingEntity> enemiesNear(Ctx c, Vec3d center, double r) {
		return c.w.getEntitiesByClass(LivingEntity.class, Box.of(center, 2 * r, 2 * r, 2 * r),
				e -> isEnemy(c, e) && e.squaredDistanceTo(center) <= r * r);
	}

	/** Конец луча: до первого блока или на полную дальность. */
	public static Vec3d blockEnd(Ctx c, Vec3d s, Vec3d d, double range) {
		Vec3d e = s.add(d.multiply(range));
		BlockHitResult r = c.w.raycast(new RaycastContext(s, e, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, c.p));
		return r.getType() == HitResult.Type.MISS ? e : r.getPos();
	}

	/** Точка прицеливания: первое существо или блок на линии взгляда. */
	public static Vec3d aim(Ctx c, double range) {
		Vec3d s = c.p.getEyePos(), d = look(c), end = blockEnd(c, s, d, range);
		List<LivingEntity> hit = line(c, s, end, 1.0, false);
		return hit.isEmpty() ? end : hit.get(0).getPos().add(0, hit.get(0).getHeight() * 0.5, 0);
	}

	public static List<LivingEntity> line(Ctx c, Vec3d s, Vec3d e, double width, boolean all) {
		Box box = new Box(s, e).expand(width + 1);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity t : c.w.getEntitiesByClass(LivingEntity.class, box, x -> isEnemy(c, x))) {
			if (t.getBoundingBox().expand(width * 0.5).raycast(s, e).isPresent()) out.add(t);
		}
		out.sort(Comparator.comparingDouble(t -> t.squaredDistanceTo(s)));
		if (!all && out.size() > 1) return new ArrayList<>(out.subList(0, 1));
		return out;
	}

	public static boolean inCone(Vec3d origin, Vec3d dirFlat, Vec3d point, double len, double halfAngleRad) {
		Vec3d to = new Vec3d(point.x - origin.x, 0, point.z - origin.z);
		double l = to.length();
		if (l > len) return false;
		if (l < 0.8) return true;
		return Math.acos(Math.max(-1, Math.min(1, to.normalize().dotProduct(dirFlat)))) <= halfAngleRad;
	}

	public static void hurt(Ctx c, LivingEntity t, double amount) {
		t.timeUntilRegen = 0;
		t.damage(c.w.getDamageSources().indirectMagic(c.p, c.p), (float) amount);
	}

	public static void push(Entity e, Vec3d v) {
		e.setVelocity(e.getVelocity().add(v));
		e.velocityModified = true;
	}

	public static void particles(ServerWorld w, ParticleEffect pe, Vec3d p, int count, double spread, double speed) {
		w.spawnParticles(pe, p.x, p.y, p.z, count, spread, spread, spread, speed);
	}

	public static void beam(ServerWorld w, ParticleEffect pe, Vec3d a, Vec3d b, double step) {
		Vec3d d = b.subtract(a);
		double len = d.length();
		int n = Math.max(1, (int) (len / step));
		Vec3d dn = len < 1.0E-6 ? new Vec3d(0, 0, 1) : d.multiply(1.0 / len);
		Vec3d[] bs = basis(dn);
		for (int i = 0; i <= n; i++) {
			Vec3d p = a.add(d.multiply(i / (double) n));
			w.spawnParticles(pe, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
			if (step <= 1.0) {
				// две закрученные нити вокруг оси луча — объём вместо тонкой линии
				for (int j = 0; j < 2; j++) {
					double ang = i * 0.9 + j * Math.PI;
					Vec3d o = p.add(bs[0].multiply(Math.cos(ang) * 0.16)).add(bs[1].multiply(Math.sin(ang) * 0.16));
					w.spawnParticles(pe, o.x, o.y, o.z, 1, 0, 0, 0, 0);
				}
			}
		}
	}

	/** Две перпендикулярные оси к направлению d (для кругов и спиралей вокруг него). */
	public static Vec3d[] basis(Vec3d d) {
		Vec3d up = Math.abs(d.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
		Vec3d a1 = d.crossProduct(up).normalize();
		Vec3d a2 = d.crossProduct(a1).normalize();
		return new Vec3d[]{a1, a2};
	}

	/** Прямая линия частиц с заданным шагом. */
	public static void line(ServerWorld w, ParticleEffect pe, Vec3d a, Vec3d b, double step) {
		Vec3d d = b.subtract(a);
		int n = Math.max(1, (int) (d.length() / step));
		for (int i = 0; i <= n; i++) {
			Vec3d p = a.add(d.multiply(i / (double) n));
			w.spawnParticles(pe, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	/** Точки на поверхности сферы. */
	public static void sphere(ServerWorld w, ParticleEffect pe, Vec3d c, double r, int n) {
		for (int i = 0; i < n; i++) {
			double z = w.random.nextDouble() * 2 - 1, a = w.random.nextDouble() * Math.PI * 2, s = Math.sqrt(1 - z * z);
			w.spawnParticles(pe, c.x + s * Math.cos(a) * r, c.y + z * r, c.z + s * Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	private static int mix(int rgb, int to, double k) {
		int r = (int) (((rgb >> 16) & 255) * (1 - k) + ((to >> 16) & 255) * k);
		int g = (int) (((rgb >> 8) & 255) * (1 - k) + ((to >> 8) & 255) * k);
		int b = (int) ((rgb & 255) * (1 - k) + (to & 255) * k);
		return (r << 16) | (g << 8) | b;
	}

	/** Светящийся шар: раскалённое ядро, цветная оболочка, внешний ореол и искры — виден как настоящий шар (огненный, тёмный, световой...). */
	public static void solidBall(ServerWorld w, Vec3d c, int rgb, double r, ParticleEffect accent) {
		w.spawnParticles(dust(mix(rgb, 0xFFFFFF, 0.65), 4.0f), c.x, c.y, c.z, 3, r * 0.1, r * 0.1, r * 0.1, 0);
		sphere(w, dust(mix(rgb, 0xFFFFFF, 0.2), 3.0f), c, r * 0.5, 7);
		sphere(w, dust(rgb, 2.2f), c, r * 0.85, 12);
		sphere(w, dust(mix(rgb, 0x000000, 0.25), 1.6f), c, r * 1.15, 10);
		sphere(w, accent, c, r * 1.25, 5);
	}

	/** Струя: непрерывная лента между точками (вода, молния, тьма), с яркой сердцевиной и брызгами. */
	public static void ribbon(ServerWorld w, int rgb, ParticleEffect accent, Vec3d a, Vec3d b) {
		Vec3d d = b.subtract(a);
		int n = Math.max(1, (int) (d.length() / 0.18));
		for (int i = 0; i <= n; i++) {
			Vec3d p = a.add(d.multiply(i / (double) n));
			w.spawnParticles(dust(rgb, 2.0f), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0);
			if (i % 2 == 0) w.spawnParticles(dust(mix(rgb, 0xFFFFFF, 0.7), 1.1f), p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
			if (i % 3 == 0) w.spawnParticles(accent, p.x, p.y, p.z, 1, 0.12, 0.12, 0.12, 0.02);
		}
	}

	/** Магический круг в плоскости (u, v): два кольца, руны-риски, две звезды (гексаграмма), внутренний круг и узлы. */
	public static void circle(ServerWorld w, int rgb, Vec3d c, Vec3d u, Vec3d v, double r, double rot) {
		ParticleEffect main = dust(rgb, 1.1f), bright = dust(mix(rgb, 0xFFFFFF, 0.5), 0.9f);
		int nr = Math.max(24, (int) (r * 14));
		for (int i = 0; i < nr; i++) {
			double a = i * Math.PI * 2 / nr + rot * 0.2;
			Vec3d o = pt(c, u, v, a, r), o2 = pt(c, u, v, a, r * 0.86);
			w.spawnParticles(main, o.x, o.y, o.z, 1, 0, 0, 0, 0);
			if (i % 2 == 0) w.spawnParticles(main, o2.x, o2.y, o2.z, 1, 0, 0, 0, 0);
		}
		for (int i = 0; i < 24; i++) {
			double a = i * Math.PI * 2 / 24 + rot * 0.2;
			line(w, bright, pt(c, u, v, a, r * 0.88), pt(c, u, v, a, r * 0.98), 0.3);
		}
		for (int t = 0; t < 2; t++) {
			Vec3d[] tri = new Vec3d[3];
			for (int k = 0; k < 3; k++) tri[k] = pt(c, u, v, rot * (t == 0 ? 1 : -0.6) + t * Math.PI / 3 + k * Math.PI * 2 / 3, r * 0.8);
			for (int k = 0; k < 3; k++) line(w, main, tri[k], tri[(k + 1) % 3], 0.3);
		}
		int ni = Math.max(12, (int) (r * 7));
		for (int i = 0; i < ni; i++) {
			Vec3d o = pt(c, u, v, i * Math.PI * 2 / ni - rot, r * 0.38);
			w.spawnParticles(bright, o.x, o.y, o.z, 1, 0, 0, 0, 0);
		}
		for (int k = 0; k < 6; k++) {
			Vec3d node = pt(c, u, v, rot + Math.PI / 3 * k, r * 0.8);
			for (int i = 0; i < 6; i++) {
				Vec3d o = pt(node, u, v, i * Math.PI / 3, r * 0.1);
				w.spawnParticles(bright, o.x, o.y, o.z, 1, 0, 0, 0, 0);
			}
		}
	}

	private static Vec3d pt(Vec3d c, Vec3d u, Vec3d v, double a, double rad) {
		return c.add(u.multiply(Math.cos(a) * rad)).add(v.multiply(Math.sin(a) * rad));
	}

	/** Круг на земле. */
	public static void circleFlat(ServerWorld w, int rgb, Vec3d c, double r, double rot) {
		circle(w, rgb, c, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), r, rot);
	}

	/** Круг в воздухе, повёрнутый лицом против направления d (стоит «щитом» перед кастером). */
	public static void circleFacing(ServerWorld w, int rgb, Vec3d c, Vec3d d, double r, double rot) {
		Vec3d[] b = basis(d.normalize());
		circle(w, rgb, c, b[0], b[1], r, rot);
	}

	/** Вращающийся круг на земле в точке цели в течение ticks тиков. */
	public static void groundCircle(Ctx c, int rgb, Vec3d at, double r, int draws) {
		Tasks.repeat(draws, 3, k -> {
			if (!c.live()) return;
			circleFlat(c.w, rgb, at.add(0, 0.08, 0), r * (0.6 + 0.4 * Math.min(1.0, k / 2.0)), k * 0.4);
		});
	}

	public static void ring(ServerWorld w, ParticleEffect pe, Vec3d center, double r, int points) {
		for (int i = 0; i < points; i++) {
			double a = i * Math.PI * 2 / points;
			w.spawnParticles(pe, center.x + Math.cos(a) * r, center.y, center.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	public static void sound(ServerWorld w, Vec3d p, SoundEvent s, float vol, float pitch) {
		if (s == null) return;
		w.playSound(null, p.x, p.y, p.z, s, SoundCategory.PLAYERS, vol, pitch);
	}

	public static void sound(ServerWorld w, Vec3d p, String path, float vol, float pitch) {
		sound(w, p, snd(path), vol, pitch);
	}

	/** Поверхность земли под/над точкой p (для шипов и т.п.). */
	public static Vec3d ground(ServerWorld w, Vec3d p) {
		BlockPos.Mutable m = new BlockPos.Mutable(p.x, p.y + 2, p.z);
		for (int i = 0; i < 8; i++) {
			if (!w.getBlockState(m).isAir()) break;
			m.move(0, -1, 0);
		}
		return new Vec3d(p.x, m.getY() + 1.0, p.z);
	}

	/** Эффект по id из реестра ("slowness", "wither"...); null, если такого нет. */
	public static RegistryEntry<StatusEffect> eff(String id) {
		return Registries.STATUS_EFFECT.getEntry(Identifier.ofVanilla(id)).map(e -> (RegistryEntry<StatusEffect>) e).orElse(null);
	}

	/** Накладывает эффект на цель; id "fire" — поджог (dur в тиках → секунды). */
	public static void apply(Ctx c, LivingEntity t, String id, int dur, int amp) {
		if (id.equals("fire")) { t.setOnFireFor(Math.max(1, dur / 20)); return; }
		RegistryEntry<StatusEffect> e = eff(id);
		if (e != null) t.addStatusEffect(new StatusEffectInstance(e, dur, amp), c.p);
	}

	/** Летящий снаряд: виден в полёте (яркое ядро, шлейф, вращающиеся искры), на попадании вызывает onHit(точка). */
	public static void missile(Ctx c, Vec3d start, Vec3d dir, double speed, int maxSteps, double hitR,
							   ParticleEffect trail, int rgb, float size, java.util.function.Consumer<Vec3d> onHit) {
		final Vec3d[] pos = {start};
		final boolean[] done = {false};
		final java.util.ArrayList<Vec3d> hist = new java.util.ArrayList<>();
		final boolean water = rgb == School.WATER.color;
		Vec3d d = dir.normalize();
		Vec3d up = Math.abs(d.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
		Vec3d a1 = d.crossProduct(up).normalize(), a2 = d.crossProduct(a1).normalize();
		Tasks.repeat(maxSteps, 1, k -> {
			if (done[0]) return;
			Vec3d next = pos[0].add(d.multiply(speed));
			Vec3d stop = blockEnd(c, pos[0], d, speed + 0.3);
			boolean block = stop.distanceTo(pos[0]) < speed + 0.25;
			boolean enemy = !enemiesNear(c, next, hitR).isEmpty();
			if (block || enemy || k == maxSteps - 1) {
				done[0] = true;
				onHit.accept(block && !enemy ? stop : next);
				return;
			}
			pos[0] = next;
			hist.add(next);
			if (hist.size() > 5) hist.remove(0);
			if (water) {
				for (int i = 1; i < hist.size(); i++) ribbon(c.w, rgb, trail, hist.get(i - 1), hist.get(i));
			} else {
				solidBall(c.w, next, rgb, 0.22 + 0.13 * size, trail);
				c.w.spawnParticles(trail, next.x - d.x * 0.7, next.y - d.y * 0.7, next.z - d.z * 0.7, 4, 0.12, 0.12, 0.12, 0.01);
			}
			for (int i = 0; i < 4; i++) {
				double ang = k * 0.9 + i * Math.PI / 2;
				Vec3d o = next.add(a1.multiply(Math.cos(ang) * 0.45)).add(a2.multiply(Math.sin(ang) * 0.45));
				c.w.spawnParticles(trail, o.x, o.y, o.z, 1, 0, 0, 0, 0);
			}
		});
	}

	/** Поворот вектора вокруг оси Y на deg градусов. */
	public static Vec3d rotY(Vec3d v, double deg) {
		double a = Math.toRadians(deg), cs = Math.cos(a), sn = Math.sin(a);
		return new Vec3d(v.x * cs - v.z * sn, v.y, v.x * sn + v.z * cs);
	}
}
