package com.arcanum.mob;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Атаки с предупреждением для боссов подземелий и чемпионов Башни:
 * сначала на полу появляется круг, через полторы секунды — удар. От него можно отбежать.
 */
public final class BossAttacks {
	public static final String CHAMPION = "arc_champion";

	private static final class State {
		int time = 0, attack = 0;
		boolean enraged = false;
		final List<Vec3d> marks = new ArrayList<>();
		ServerBossBar bar;
	}

	private static final Map<MobEntity, State> STATES = new HashMap<>();

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(BossAttacks::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
	}

	private static void tick(MinecraftServer server) {
		if (server.getTicks() % 20 == 0) {
			for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
				for (MobEntity m : p.getServerWorld().getEntitiesByClass(MobEntity.class, p.getBoundingBox().expand(24, 6, 24),
						e -> e.isAlive() && (e instanceof DungeonBossEntity || e.getCommandTags().contains(CHAMPION)))) {
					STATES.computeIfAbsent(m, k -> new State());
				}
			}
		}
		STATES.entrySet().removeIf(e -> {
			MobEntity m = e.getKey();
			State s = e.getValue();
			if (!m.isAlive() || m.isRemoved() || !(m.getWorld() instanceof ServerWorld w)) {
				if (s.bar != null) s.bar.clearPlayers();
				return true;
			}
			update(w, m, s);
			return false;
		});
	}

	private static List<ServerPlayerEntity> near(ServerWorld w, MobEntity m, double radius) {
		return w.getPlayers(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
				&& Math.abs(p.getY() - m.getY()) < 4 && p.squaredDistanceTo(m) < radius * radius);
	}

	private static void ring(ServerWorld w, Vec3d c, double r, ParticleEffect particle) {
		for (int i = 0; i < 32; i++) {
			double a = i * Math.PI / 16;
			w.spawnParticles(particle, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
		}
	}

	private static void update(ServerWorld w, MobEntity m, State s) {
		boolean champion = m.getCommandTags().contains(CHAMPION);
		List<ServerPlayerEntity> players = near(w, m, 16);
		if (champion) {
			// у боссов подземелий своя полоска, чемпионам нужна отдельная
			if (s.bar == null) s.bar = new ServerBossBar(m.getDisplayName(), BossBar.Color.PURPLE, BossBar.Style.NOTCHED_10);
			s.bar.setPercent(m.getHealth() / m.getMaxHealth());
			for (ServerPlayerEntity p : new ArrayList<>(s.bar.getPlayers())) {
				if (!players.contains(p)) s.bar.removePlayer(p);
			}
			for (ServerPlayerEntity p : players) s.bar.addPlayer(p);
		}
		if (players.isEmpty()) {
			s.time = 0;
			s.marks.clear();
			return;
		}
		if (champion && !s.enraged && m.getHealth() < m.getMaxHealth() * 0.4f) {
			s.enraged = true;
			var speed = m.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
			if (speed != null) speed.setBaseValue(speed.getBaseValue() * 1.35);
			for (ServerPlayerEntity p : players) p.sendMessage(Text.literal("§cЧемпион в ярости!"), true);
			w.playSound(null, m.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 1.5f, 0.8f);
		}
		if (s.enraged && m.age % 4 == 0) {
			w.spawnParticles(ParticleTypes.FLAME, m.getX(), m.getY() + m.getHeight() / 2, m.getZ(), 3, 0.4, 0.6, 0.4, 0.01);
		}

		int period = s.enraged ? 90 : 130;
		s.time++;
		if (s.time == period) {
			s.attack = champion ? w.random.nextInt(3) : 1;
			s.marks.clear();
			if (s.attack == 1) for (ServerPlayerEntity p : players) s.marks.add(p.getPos());
			else s.marks.add(m.getPos());
			w.playSound(null, m.getBlockPos(), SoundEvents.ENTITY_EVOKER_PREPARE_ATTACK, SoundCategory.HOSTILE, 1.5f, 0.7f);
		}
		if (s.time >= period && s.time < period + 30) {
			if (s.time % 4 == 0) {
				for (Vec3d c : s.marks) {
					if (s.attack == 0) ring(w, c, 5, ParticleTypes.FLAME);
					else if (s.attack == 1) ring(w, c, 2.2, ParticleTypes.SOUL_FIRE_FLAME);
					else ring(w, c, 1.5, ParticleTypes.CRIT);
				}
			}
		}
		if (s.time >= period + 30) {
			strike(w, m, s);
			s.time = 0;
			s.marks.clear();
		}
	}

	private static void strike(ServerWorld w, MobEntity m, State s) {
		var attribute = m.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
		float damage = attribute == null ? 8 : (float) attribute.getValue();
		if (s.attack == 2) { // рывок к ближайшему игроку
			List<ServerPlayerEntity> players = near(w, m, 16);
			if (players.isEmpty()) return;
			Vec3d v = players.get(0).getPos().subtract(m.getPos()).normalize().multiply(1.5);
			m.setVelocity(v.x, 0.25, v.z);
			m.velocityModified = true;
			w.playSound(null, m.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ATTACK, SoundCategory.HOSTILE, 1.2f, 1.0f);
			return;
		}
		double radius = s.attack == 0 ? 5 : 2.2;
		for (Vec3d c : s.marks) {
			for (ServerPlayerEntity p : near(w, m, 24)) {
				double dx = p.getX() - c.x, dz = p.getZ() - c.z;
				if (dx * dx + dz * dz <= radius * radius) {
					p.damage(w.getDamageSources().mobAttack(m), damage * 1.3f);
					p.takeKnockback(1.0, c.x - p.getX() + 0.01, c.z - p.getZ());
					p.velocityModified = true;
				}
			}
			w.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, s.attack == 0 ? 10 : 3, radius / 2, 0.2, radius / 2, 0);
			w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.HOSTILE, 1.0f, 1.0f);
		}
	}
}
