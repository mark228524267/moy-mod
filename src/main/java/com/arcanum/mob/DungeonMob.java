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

	private boolean ranged() { return kind().equals("cultist"); }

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
	}

	@Override
	public void shootAt(LivingEntity target, float pullProgress) {
		if (!(getWorld() instanceof ServerWorld w)) return;
		Vec3d a = getEyePos(), b = target.getEyePos(), d = b.subtract(a);
		int steps = Math.max(1, (int) (d.length() / 0.5));
		for (int i = 0; i < steps; i++) {
			Vec3d p = a.add(d.multiply(i / (double) steps));
			w.spawnParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
		}
		target.damage(w.getDamageSources().indirectMagic(this, this), (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE));
		Fx.sound(w, getPos(), Fx.snd("entity.evoker.cast_spell"), 0.7f, 1.3f);
	}

	@Override
	public boolean tryAttack(Entity target) {
		boolean ok = super.tryAttack(target);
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
			case "skeleton_knight" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
			case "dark_knight" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
			case "goblin" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
			case "cultist" -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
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
	}

	protected void set(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> a, double v) {
		var inst = getAttributeInstance(a);
		if (inst != null) inst.setBaseValue(v);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return Fx.snd(kind().equals("cultist") ? "entity.illusioner.ambient" : kind().equals("golem_guardian") ? "entity.iron_golem.step" : "entity.zombie.ambient");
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
