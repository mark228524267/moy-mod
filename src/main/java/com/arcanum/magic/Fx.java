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
import net.minecraft.particle.ParticleTypes;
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

	private static final java.util.Map<Object, Integer> DUST_RGB = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	public static DustParticleEffect dust(int rgb, float size) {
		DustParticleEffect d = new DustParticleEffect(new Vector3f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f), size);
		DUST_RGB.put(d, rgb);
		return d;
	}

	/** Цвет эффекта по частице: пыль помнит свой цвет, частицы школ и ванильные частицы сопоставлены вручную. */
	public static int rgbOf(ParticleEffect pe) {
		Integer d = DUST_RGB.get(pe);
		if (d != null) return d;
		for (School sc : School.values()) if (sc.particle() == pe) return sc.color;
		if (pe == ParticleTypes.FLAME || pe == ParticleTypes.LAVA) return 0xFF6A10;
		if (pe == ParticleTypes.SOUL_FIRE_FLAME) return 0x3FD0FF;
		if (pe == ParticleTypes.BUBBLE || pe == ParticleTypes.SPLASH || pe == ParticleTypes.RAIN) return 0x3FA7FF;
		if (pe == ParticleTypes.SQUID_INK) return 0x8B3CC4;
		if (pe == ParticleTypes.END_ROD) return 0xFFE680;
		if (pe == ParticleTypes.ELECTRIC_SPARK) return 0xFFF23A;
		if (pe == ParticleTypes.SMOKE) return 0x9A9AA5;
		if (pe == ParticleTypes.CLOUD) return 0xD6EEF5;
		if (pe == ParticleTypes.ENCHANT) return 0xFF3D5A;
		return 0xB8C8FF;
	}

	private static boolean fireish(int rgb) {
		return ((rgb >> 16) & 255) >= 0xE0 && ((rgb >> 8) & 255) <= 0x90 && (rgb & 255) <= 0x60;
	}

	/** Вид текстуры луча: 0 — энергия, 1 — водяная струя, 2 — молния. */
	private static int rayStyle(int rgb) {
		return rgb == School.LIGHTNING.color ? 2 : rgb == School.WATER.color ? 1 : 0;
	}

	// ---------------- настоящие модели эффектов (SpellFxEntity рисуется на клиенте) ----------------

	/** Светящийся шар. style: 0 — обычный, 1 — огонь, 3 — вспышка взрыва. */
	public static SpellFxEntity orbFx(ServerWorld w, Vec3d at, int rgb, float size, int life, int style) {
		return SpellFxEntity.spawn(w, SpellFxEntity.ORB, at, rgb, size, life, style, null);
	}

	/** Вспышка в точке попадания / взрыва. */
	public static void flash(ServerWorld w, Vec3d at, int rgb, float size) {
		orbFx(w, at, rgb, Math.max(0.6f, size * 0.7f), 9, 3);
	}

	/** Вращающийся многослойный магический круг; normal — куда «смотрит» круг (вверх = лежит на земле). */
	public static void circleFx(ServerWorld w, Vec3d c, Vec3d normal, int rgb, double r, int life) {
		SpellFxEntity.spawn(w, SpellFxEntity.CIRCLE, c, rgb, (float) r, life, 0, normal);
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

	/** Луч света/воды/молнии между точками: настоящий светящийся луч (+ немного частиц школы). */
	public static void beam(ServerWorld w, ParticleEffect pe, Vec3d a, Vec3d b, double step) {
		Vec3d d = b.subtract(a);
		double len = d.length();
		if (len < 0.05) return;
		int rgb = rgbOf(pe);
		boolean dustBeam = pe instanceof DustParticleEffect;
		float width = dustBeam ? 0.10f + (float) step * 0.10f : 0.14f + (float) step * 0.10f;
		SpellFxEntity.spawn(w, SpellFxEntity.BEAM, a, rgb, width, 8, rayStyle(rgb), d);
		if (!dustBeam) {
			int n = Math.max(1, (int) (len / 1.6));
			for (int i = 0; i <= n; i++) {
				Vec3d p = a.add(d.multiply(i / (double) n));
				w.spawnParticles(pe, p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.01);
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
		circleFx(w, c, new Vec3d(0, 1, 0), rgb, r, 10);
	}

	/** Круг в воздухе, повёрнутый лицом против направления d (стоит «щитом» перед кастером). */
	public static void circleFacing(ServerWorld w, int rgb, Vec3d c, Vec3d d, double r, double rot) {
		circleFx(w, c, d.normalize(), rgb, r, 10);
	}

	/** Вращающийся круг на земле в точке цели в течение ticks тиков. */
	public static void groundCircle(Ctx c, int rgb, Vec3d at, double r, int draws) {
		circleFx(c.w, at.add(0, 0.06, 0), new Vec3d(0, 1, 0), rgb, r, draws * 3 + 8);
	}

	/** Расходящееся светящееся кольцо-ударная волна и несколько искр школы. */
	public static void ring(ServerWorld w, ParticleEffect pe, Vec3d center, double r, int points) {
		SpellFxEntity.spawn(w, SpellFxEntity.SHOCK, center, rgbOf(pe), (float) (Math.max(0.6, r) / 0.86), 12, 0, new Vec3d(0, 1, 0));
		if (pe instanceof DustParticleEffect) return;
		int n = Math.min(points, 10);
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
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

	/** Летящий снаряд — настоящий огненный/световой/тёмный шар, водяная струя или молния; на попадании вспыхивает. */
	public static void missile(Ctx c, Vec3d start, Vec3d dir, double speed, int maxSteps, double hitR,
							   ParticleEffect trail, int rgb, float size, java.util.function.Consumer<Vec3d> onHit) {
		final Vec3d[] pos = {start};
		final boolean[] done = {false};
		final boolean water = rgb == School.WATER.color, bolt = rgb == School.LIGHTNING.color;
		Vec3d d = dir.normalize();
		final SpellFxEntity fx;
		if (water) fx = SpellFxEntity.spawn(c.w, SpellFxEntity.STREAM, start, rgb, 0.2f + 0.05f * size, maxSteps + 6, 1, d.multiply(2.0 + 0.4 * size));
		else if (bolt) fx = SpellFxEntity.spawn(c.w, SpellFxEntity.STREAM, start, rgb, 0.25f + 0.05f * size, maxSteps + 6, 2, d.multiply(2.4));
		else fx = orbFx(c.w, start, rgb, 0.25f + 0.12f * size, maxSteps + 6, fireish(rgb) ? 1 : 0);
		Tasks.repeat(maxSteps, 1, k -> {
			if (done[0]) return;
			Vec3d next = pos[0].add(d.multiply(speed));
			Vec3d stop = blockEnd(c, pos[0], d, speed + 0.3);
			boolean block = stop.distanceTo(pos[0]) < speed + 0.25;
			boolean enemy = !enemiesNear(c, next, hitR).isEmpty();
			if (block || enemy || k == maxSteps - 1) {
				done[0] = true;
				Vec3d hit = block && !enemy ? stop : next;
				if (fx != null) fx.discard();
				flash(c.w, hit, rgb, (float) Math.max(1.0, hitR * 1.2));
				onHit.accept(hit);
				return;
			}
			pos[0] = next;
			if (fx != null) fx.setPosition(next.x, next.y, next.z);
			c.w.spawnParticles(trail, next.x - d.x * 0.5, next.y - d.y * 0.5, next.z - d.z * 0.5, 2, 0.1, 0.1, 0.1, 0.01);
		});
	}

	/** Поворот вектора вокруг оси Y на deg градусов. */
	public static Vec3d rotY(Vec3d v, double deg) {
		double a = Math.toRadians(deg), cs = Math.cos(a), sn = Math.sin(a);
		return new Vec3d(v.x * cs - v.z * sn, v.y, v.x * sn + v.z * cs);
	}
}
