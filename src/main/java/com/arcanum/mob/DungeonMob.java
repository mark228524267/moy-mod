package com.arcanum.mob;

import com.arcanum.ModEntities;
import com.arcanum.magic.Fx;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.World;

/** Общий класс всех новых гуманоидных мобов (гоблин, разбойник, орк, гуль, скелет-рыцарь, культист, тёмный рыцарь, страж-голем). */
public class DungeonMob extends HostileEntity implements RangedAttackMob {
	public DungeonMob(EntityType<? extends DungeonMob> type, World world) {
		super(type, world);
	}

	public String kind() { return Registries.ENTITY_TYPE.getId(getType()).getPath(); }

	public static DefaultAttributeContainer.Builder attrs(ModEntities.Stats s) {
		return HostileEntity.createHostileAttributes()
				.add(EntityAttributes.GENERIC_MAX_HEALTH, s.hp())
				.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, s.dmg())
				.add(EntityAttributes.GENERIC_MOVEMENT_SPEED, s.speed())
				.add(EntityAttributes.GENERIC_ARMOR, s.armor())
				.add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, s.kb())
				.add(EntityAttributes.GENERIC_FOLLOW_RANGE, 30);
	}

	private boolean ranged() { return kind().equals("cultist") || kind().equals("hydra") || kind().equals("necromancer"); }

	/** Скелет-рыцарь: перед ударом стучит мечом в щит (3 раза), потом бьёт. */
	private int windup = 0;
	private boolean armed = false;

	@Override
	protected void mobTick() {
		super.mobTick();
		if (!(getWorld() instanceof ServerWorld w)) return;
		if (windup > 0) {
			windup--;
			getNavigation().stop();
			if (windup == 20 || windup == 12 || windup == 4) {
				swingHand(Hand.OFF_HAND);
				Fx.sound(w, getPos(), "item.shield.block", 1.2f, 0.7f + (24 - windup) * 0.02f);
				Vec3d f = getRotationVec(1.0f);
				w.spawnParticles(ParticleTypes.CRIT, getX() + f.x * 0.7, getY() + 1.2, getZ() + f.z * 0.7, 8, 0.2, 0.2, 0.2, 0.2);
			}
			if (windup == 0) armed = true;
		}
		if (kind().equals("cyclops") && age % 90 == 0 && getTarget() != null && squaredDistanceTo(getTarget()) < 49) {
			Fx.sound(w, getPos(), "entity.iron_golem.attack", 1.5f, 0.5f);
			w.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 4, 2.0, 0.1, 2.0, 0);
			for (PlayerEntity p : w.getEntitiesByClass(PlayerEntity.class, getBoundingBox().expand(5, 2, 5), e -> true)) {
				p.damage(w.getDamageSources().mobAttack(this), (float) (getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 0.6));
				p.takeKnockback(1.0, getX() - p.getX(), getZ() - p.getZ());
				p.velocityModified = true;
			}
		}
	}

	@Override
	protected void initGoals() {
		goalSelector.add(1, new SwimGoal(this));
		if (ranged()) goalSelector.add(2, new ProjectileAttackGoal(this, 1.0, 40, 16.0f));
		else goalSelector.add(2, new MeleeAttackGoal(this, 1.1, false));
		goalSelector.add(5, new WanderAroundFarGoal(this, 0.8));
		goalSelector.add(6, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f));
		goalSelector.add(6, new LookAroundGoal(this));
		targetSelector.add(1, new RevengeGoal(this));
		targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
		targetSelector.add(3, new ActiveTargetGoal<>(this, CitizenEntity.class, true));
	}

	@Override
	public void shootAt(LivingEntity target, float pullProgress) {
		if (!(getWorld() instanceof ServerWorld w)) return;
		Vec3d a = getEyePos(), b = target.getEyePos(), d = b.subtract(a);
		int steps = Math.max(1, (int) (d.length() / 0.5));
		for (int i = 0; i < steps; i++) {
			Vec3d p = a.add(d.multiply(i / (double) steps));
			w.spawnParticles(kind().equals("hydra") ? ParticleTypes.FLAME : kind().equals("necromancer") ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
		}
		if (kind().equals("hydra")) target.setOnFireFor(5);
		if (kind().equals("necromancer")) { var wi = Fx.eff("wither"); if (wi != null && target instanceof LivingEntity tl) tl.addStatusEffect(new StatusEffectInstance(wi, 80, 1), this); }
		target.damage(w.getDamageSources().indirectMagic(this, this), (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE));
		Fx.sound(w, getPos(), Fx.snd("entity.evoker.cast_spell"), 0.7f, 1.3f);
	}

	@Override
	public boolean tryAttack(Entity target) {
		if (kind().equals("skeleton_knight")) {
			if (windup > 0) return false;
			if (!armed) { windup = 24; return false; }
			armed = false;
		}
		boolean ok = super.tryAttack(target);
		if (ok && target instanceof LivingEntity l2) {
			if (kind().equals("hellhound")) l2.setOnFireFor(4);
			if (kind().equals("minotaur")) {
				l2.takeKnockback(1.4, getX() - l2.getX(), getZ() - l2.getZ());
				l2.velocityModified = true;
			}
		}
		if (ok && target instanceof LivingEntity ld) {
			String k = kind();
			if (k.equals("shadow_assassin")) {
				var bl = Fx.eff("blindness"); var wi = Fx.eff("wither");
				if (bl != null) ld.addStatusEffect(new StatusEffectInstance(bl, 60, 0), this);
				if (wi != null) ld.addStatusEffect(new StatusEffectInstance(wi, 80, 1), this);
			}
			if (k.equals("ice_giant")) {
				var sl = Fx.eff("slowness");
				if (sl != null) ld.addStatusEffect(new StatusEffectInstance(sl, 100, 2), this);
				ld.takeKnockback(1.2, getX() - ld.getX(), getZ() - ld.getZ());
				ld.velocityModified = true;
			}
			if (k.equals("werewolf")) heal(2.0f);
		}
		if (ok && target instanceof LivingEntity l && kind().equals("ghoul")) {
			var e = Fx.eff("hunger");
			if (e != null) l.addStatusEffect(new StatusEffectInstance(e, 120, 1), this);
		}
		return ok;
	}

	@Override
	protected void initEquipment(Random random, LocalDifficulty difficulty) {
		super.initEquipment(random, difficulty);
		switch (kind()) {
			case "bandit" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			case "orc" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
			case "skeleton_knight" -> { equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD)); equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD)); }
			case "minotaur" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
			case "cyclops" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
			case "dark_knight" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
			case "goblin" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
			case "cultist", "necromancer" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
			case "shadow_assassin" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			default -> { }
		}
	}

	/** Усиление моба для этажа подземелья: здоровье +6%, урон +4%, броня +0.15 за этаж. */
	public void scaleToFloor(int floor) {
		ModEntities.Stats s = ModEntities.stats(kind());
		if (s == null) return;
		set(EntityAttributes.GENERIC_MAX_HEALTH, s.hp() * (1 + 0.06 * floor));
		set(EntityAttributes.GENERIC_ATTACK_DAMAGE, s.dmg() * (1 + 0.04 * floor));
		set(EntityAttributes.GENERIC_ARMOR, Math.min(25.0, s.armor() + 0.15 * floor));
		setHealth(getMaxHealth());
		com.arcanum.magic.Levels.tag(this);
	}

	protected void set(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> a, double v) {
		var inst = getAttributeInstance(a);
		if (inst != null) inst.setBaseValue(v);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Fx.snd(kind().equals("cultist") ? "entity.illusioner.ambient" : kind().equals("golem_guardian") || kind().equals("cyclops") ? "entity.iron_golem.step" : "entity.zombie.ambient");
	}
	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return Fx.snd(kind().equals("golem_guardian") ? "entity.iron_golem.hurt" : "entity.zombie.hurt");
	}
	@Override
	protected SoundEvent getDeathSound() {
		return Fx.snd(kind().equals("golem_guardian") ? "entity.iron_golem.death" : "entity.zombie.death");
	}
}
