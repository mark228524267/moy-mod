package com.arcanum.gear;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Умения классов. Сила растёт с уровнем опыта игрока. */
public final class ClassSkills {
	public static final String MINION = "arc_minion";
	/** Призванные волки и время их исчезновения (тики сервера). */
	private static final Map<WolfEntity, Integer> MINIONS = new HashMap<>();

	private static List<LivingEntity> enemies(ServerPlayerEntity p, double radius) {
		return p.getServerWorld().getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(radius),
				e -> e instanceof Monster && e.isAlive() && p.canSee(e));
	}

	/** Возвращает перезарядку в тиках. */
	public static int use(ServerPlayerEntity p, SigilItem.Kind kind, boolean second) {
		ServerWorld w = p.getServerWorld();
		int level = Math.min(60, p.experienceLevel);
		return switch (kind) {
			case WARRIOR -> {
				if (second) {
					Vec3d look = p.getRotationVec(1.0f);
					p.setVelocity(look.x * 1.6, 0.35, look.z * 1.6);
					p.velocityModified = true;
					w.spawnParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 20, 0.4, 0.1, 0.4, 0.05);
					yield 60;
				}
				for (LivingEntity e : enemies(p, 4.5)) {
					e.damage(w.getDamageSources().playerAttack(p), 8 + level * 0.5f);
					e.takeKnockback(1.0, p.getX() - e.getX(), p.getZ() - e.getZ());
				}
				w.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.getX(), p.getY() + 1, p.getZ(), 16, 2.0, 0.2, 2.0, 0);
				w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 1.2f, 0.7f);
				yield 100;
			}
			case SUMMONER -> {
				if (second) {
					List<LivingEntity> found = enemies(p, 16);
					if (found.isEmpty()) {
						p.sendMessage(Text.literal("Рядом нет врагов"), true);
						yield 20;
					}
					for (WolfEntity wolf : MINIONS.keySet()) {
						if (wolf.getOwner() == p) wolf.setTarget(found.get(0));
					}
					found.get(0).addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0));
					yield 40;
				}
				int count = level >= 15 ? 4 : 2;
				for (int i = 0; i < count; i++) summon(p, 20 * 60, 20 + level);
				w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, SoundCategory.PLAYERS, 1.0f, 1.0f);
				yield 20 * 45;
			}
			case NECRO -> {
				List<LivingEntity> found = enemies(p, 8);
				if (found.isEmpty()) {
					p.sendMessage(Text.literal("Рядом нет врагов"), true);
					yield 20;
				}
				float stolen = 0;
				for (LivingEntity e : found) {
					if (second) {
						e.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 160, 1));
						e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 160, 1));
					} else if (e.damage(w.getDamageSources().indirectMagic(p, p), 6 + level * 0.3f)) {
						stolen += 2;
					}
					w.spawnParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.5, 0.3, 0.03);
				}
				p.heal(Math.min(10, stolen));
				w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_WITHER_SHOOT, SoundCategory.PLAYERS, 0.6f, 1.4f);
				yield second ? 240 : 140;
			}
		};
	}

	/** Волк-дух рядом с игроком. */
	public static void summon(ServerPlayerEntity p, int lifetime, double health) {
		ServerWorld w = p.getServerWorld();
		WolfEntity wolf = EntityType.WOLF.create(w);
		if (wolf == null) return;
		wolf.refreshPositionAndAngles(p.getX() + w.random.nextInt(3) - 1, p.getY(), p.getZ() + w.random.nextInt(3) - 1, p.getYaw(), 0);
		wolf.setOwner(p);
		wolf.addCommandTag(MINION);
		wolf.setCustomName(Text.literal("Дух-слуга"));
		var max = wolf.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH);
		if (max != null) max.setBaseValue(health);
		wolf.setHealth((float) health);
		wolf.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, lifetime, 0));
		MINIONS.put(wolf, p.getServer().getTicks() + lifetime);
		w.spawnEntity(wolf);
		w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, wolf.getX(), wolf.getY() + 0.5, wolf.getZ(), 15, 0.3, 0.3, 0.3, 0.02);
	}

	/** Слуги, оставшиеся после перезахода в мир, исчезают сразу. */
	public static void loaded(WolfEntity wolf) {
		if (wolf.getCommandTags().contains(MINION)) MINIONS.putIfAbsent(wolf, 0);
	}

	public static void tick(MinecraftServer server) {
		if (server.getTicks() % 20 != 0) return;
		MINIONS.entrySet().removeIf(e -> {
			if (e.getKey().isRemoved()) return true;
			if (server.getTicks() < e.getValue()) return false;
			e.getKey().discard();
			return true;
		});
	}

	public static void reset() {
		MINIONS.clear();
	}
}
