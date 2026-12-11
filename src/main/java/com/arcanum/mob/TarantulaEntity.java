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

/** Гигантский паук-тарантул: крупный, мохнатый, ядовитый. Живёт в шахтах и подземельях. */
public class TarantulaEntity extends SpiderEntity implements MineMob {
	public TarantulaEntity(EntityType<? extends SpiderEntity> type, World world) {
		super(type, world);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return SpiderEntity.createSpiderAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 55)
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.33);
	}

	@Override
	public boolean tryAttack(Entity target) {
		boolean ok = super.tryAttack(target);
		if (ok && target instanceof LivingEntity l) l.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 140, 1), this);
		return ok;
	}
}
