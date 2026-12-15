package com.arcanum.mob;

import com.arcanum.magic.Fx;
import com.arcanum.magic.MagicManager;
import com.arcanum.net.OpenScreenPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** Житель города (бессмертный NPC). Роль определяется типом: citizen, smith, merchant, king, guard. */
public class CitizenEntity extends PathAwareEntity {
	public CitizenEntity(EntityType<? extends CitizenEntity> type, World world) {
		super(type, world);
		setPersistent();
		setInvulnerable(true);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return PathAwareEntity.createMobAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, 40)
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28)
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8)
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24);
	}

	public String role() { return Registries.ENTITY_TYPE.getId(getType()).getPath(); }

	@Override
	protected void initGoals() {
		goalSelector.add(1, new SwimGoal(this));
		if (role().equals("guard")) { // стража бросается на любых враждебных монстров
			goalSelector.add(2, new MeleeAttackGoal(this, 1.15, true));
			targetSelector.add(1, new ActiveTargetGoal<>(this, HostileEntity.class, true));
			targetSelector.add(2, new ActiveTargetGoal<>(this, SlimeEntity.class, true));
		} else { // все остальные жители боятся монстров и убегают от них
			goalSelector.add(1, new FleeEntityGoal<>(this, HostileEntity.class, 16.0f, 1.0, 1.5));
			goalSelector.add(1, new FleeEntityGoal<>(this, SlimeEntity.class, 12.0f, 1.0, 1.4));
		}
		if (!role().equals("guard") && !role().equals("king")) goalSelector.add(4, new WanderAroundFarGoal(this, 0.6));
		goalSelector.add(5, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
		goalSelector.add(6, new LookAroundGoal(this));
	}

	@Override
	public void tickMovement() {
		super.tickMovement();
		// испуганный житель: над головой «пот страха», пока рядом монстр
		if (!getWorld().isClient && age % 15 == 0 && !role().equals("guard") && getWorld() instanceof ServerWorld sw
				&& !sw.getEntitiesByClass(HostileEntity.class, getBoundingBox().expand(10, 4, 10), e -> e.isAlive()).isEmpty()) {
			sw.spawnParticles(ParticleTypes.SPLASH, getX(), getY() + getHeight() + 0.2, getZ(), 4, 0.25, 0.1, 0.25, 0.02);
		}
	}

	@Override
	public ActionResult interactMob(PlayerEntity player, Hand hand) {
		if (hand == Hand.MAIN_HAND && !getWorld().isClient && player instanceof ServerPlayerEntity sp) {
			MagicManager.sync(sp);
			ServerPlayNetworking.send(sp, new OpenScreenPayload(role()));
		}
		return ActionResult.SUCCESS;
	}

	@Override public boolean canImmediatelyDespawn(double distanceSquared) { return false; }
	@Override protected SoundEvent getAmbientSound() { return Fx.snd("entity.villager.ambient"); }
	@Override protected SoundEvent getHurtSound(DamageSource s) { return Fx.snd("entity.villager.hurt"); }
	@Override protected SoundEvent getDeathSound() { return Fx.snd("entity.villager.death"); }
}
