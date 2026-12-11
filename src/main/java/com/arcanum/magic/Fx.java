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
		int n = Math.max(1, (int) (d.length() / step));
		for (int i = 0; i <= n; i++) {
			Vec3d p = a.add(d.multiply(i / (double) n));
			w.spawnParticles(pe, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
		}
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
			c.w.spawnParticles(dust(rgb, size), next.x, next.y, next.z, 6, 0.12, 0.12, 0.12, 0);
			c.w.spawnParticles(trail, next.x, next.y, next.z, 4, 0.12, 0.12, 0.12, 0.01);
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
