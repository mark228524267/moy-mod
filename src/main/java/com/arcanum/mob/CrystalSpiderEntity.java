package com.arcanum.mob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.world.World;

/** Кристальный паук: быстрый, кусается ядом и замедлением. */
public class CrystalSpiderEntity extends SpiderEntity implements MineMob {
	public CrystalSpiderEntity(EntityType<? extends SpiderEntity> type, World world) {
		super(type, world);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return SpiderEntity.createSpiderAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 26)
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.36);
	}

	@Override
	public boolean tryAttack(Entity target) {
		boolean ok = super.tryAttack(target);
		if (ok && target instanceof LivingEntity l) {
			l.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 100, 1), this);
			l.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1), this);
		}
		return ok;
	}
}
