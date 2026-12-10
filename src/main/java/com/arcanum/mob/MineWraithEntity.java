package com.arcanum.mob;

import com.arcanum.magic.Fx;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.RangedAttackMob;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Призрак шахтёра: держит дистанцию и стреляет тёмными разрядами (ослабление). */
public class MineWraithEntity extends HostileEntity implements RangedAttackMob, MineMob {
	public MineWraithEntity(EntityType<? extends MineWraithEntity> type, World world) {
		super(type, world);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return HostileEntity.createHostileAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 30)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 28);
	}

	@Override
	protected void initGoals() {
		goalSelector.add(1, new SwimGoal(this));
		goalSelector.add(2, new ProjectileAttackGoal(this, 1.0, 35, 18.0f));
		goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
		goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 10.0f));
		goalSelector.add(6, new LookAroundGoal(this));
		targetSelector.add(1, new RevengeGoal(this));
		targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
	}

	@Override
	public void shootAt(LivingEntity target, float pullProgress) {
		if (!(getWorld() instanceof ServerWorld w)) return;
		Vec3d a = getEyePos(), b = target.getEyePos();
		Vec3d d = b.subtract(a);
		int steps = Math.max(1, (int) (d.length() / 0.5));
		for (int i = 0; i < steps; i++) {
			Vec3d p = a.add(d.multiply(i / (double) steps));
			w.spawnParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
			w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
		}
		target.damage(w.getDamageSources().indirectMagic(this, this), 6.0f);
		target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 100, 0), this);
		Fx.sound(w, getPos(), Fx.snd("entity.wither.shoot"), 0.6f, 1.6f);
	}

	@Override protected SoundEvent getAmbientSound() { return Fx.snd("entity.vex.ambient"); }
	@Override protected SoundEvent getHurtSound(DamageSource s) { return Fx.snd("entity.vex.hurt"); }
	@Override protected SoundEvent getDeathSound() { return Fx.snd("entity.vex.death"); }
}
