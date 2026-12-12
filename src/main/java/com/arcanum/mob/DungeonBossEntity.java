package com.arcanum.mob;

import com.arcanum.world.DungeonManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import com.arcanum.ModEntities;

/** Босс этажа подземелья: сила растёт с номером этажа; периодически бьёт по площади. */
public class DungeonBossEntity extends DungeonMob {
	private int floor = 1, dungeon = 0;
	private final ServerBossBar bar = new ServerBossBar(Text.literal("Страж"), BossBar.Color.RED, BossBar.Style.NOTCHED_10);

	public DungeonBossEntity(EntityType<? extends DungeonBossEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	@Override
	public String kind() {
		String k = super.kind();
		return k.startsWith("boss_") ? k.substring(5) : k;
	}

	public void setup(int dungeon, int floor) {
		this.dungeon = dungeon;
		this.floor = floor;
		boolean slime = kind().equals("slime");
		set(EntityAttributes.GENERIC_MAX_HEALTH, slime ? 80000.0 : (150 + 55.0 * floor));
		set(EntityAttributes.GENERIC_ATTACK_DAMAGE, slime ? 150.0 : (6 + 0.9 * floor));
		set(EntityAttributes.GENERIC_ARMOR, slime ? 30.0 : Math.min(30.0, 4 + floor * 0.3));
		set(EntityAttributes.GENERIC_MOVEMENT_SPEED, slime ? 0.36 : 0.28);
		set(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.9);
		setHealth(getMaxHealth());
		String title = floor % 10 == 0 ? "Властелин " : "Страж ";
		setCustomName(Text.literal(slime ? "Слизь [Ур. 1]" : title + floor + "-го этажа [Ур. " + com.arcanum.magic.Levels.of(this) + "]"));
		setCustomNameVisible(true);
		bar.setName(slime ? Text.literal("Слизь") : getDisplayName());
	}

	@Override
	public void onStartedTrackingBy(ServerPlayerEntity player) {
		super.onStartedTrackingBy(player);
		bar.addPlayer(player);
	}

	@Override
	public void onStoppedTrackingBy(ServerPlayerEntity player) {
		super.onStoppedTrackingBy(player);
		bar.removePlayer(player);
	}

	@Override
	protected void mobTick() {
		super.mobTick();
		bar.setPercent(getHealth() / getMaxHealth());
		if (!doorsOpen && age % 20 == 0 && getWorld() instanceof ServerWorld dw && dw.getRegistryKey() == DungeonManager.KEY && floorMobsLeft() == 0) {
			doorsOpen = true;
			DungeonManager.openBossDoors(dw, dungeon, floor);
		}
		if (age % 100 == 0 && getTarget() != null && getWorld() instanceof ServerWorld w) {
			Vec3d o = getPos();
			for (PlayerEntity p : w.getEntitiesByClass(PlayerEntity.class, getBoundingBox().expand(7), e -> true)) {
				p.damage(w.getDamageSources().mobAttack(this), (float) (getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 0.8));
				p.takeKnockback(1.2, o.x - p.getX(), o.z - p.getZ());
				p.velocityModified = true;
			}
			w.spawnParticles(ParticleTypes.EXPLOSION, o.x, o.y + 0.5, o.z, 6, 2.5, 0.2, 2.5, 0);
		}
		if (getWorld() instanceof ServerWorld w2 && getTarget() != null) {
			if (age % 160 == 80) skill(w2);
			if (!enraged && getHealth() < getMaxHealth() * 0.5f) {
				enraged = true;
				set(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.36);
				if (!kind().equals("slime")) { summon(w2, "goblin"); summon(w2, "bandit"); }
				w2.spawnParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.5, getZ(), 20, 1, 0.5, 1, 0);
			}
		}
	}

	private boolean enraged = false;
	private int lastWarn = -100;
	private boolean doorsOpen = false;

	/** Сколько обычных монстров ещё живо на этом этаже (этаж занимает ~100×100 блоков вокруг босса). */
	private int floorMobsLeft() {
		return getWorld().getEntitiesByClass(net.minecraft.entity.mob.HostileEntity.class, getBoundingBox().expand(100, 20, 100),
				e -> e != this && e.isAlive() && !(e instanceof DungeonBossEntity)).size();
	}

	/** Пока на этаже остались монстры, босс неуязвим — сначала зачисти этаж. */
	@Override
	public boolean damage(DamageSource source, float amount) {
		if (!getWorld().isClient && !source.isIn(net.minecraft.registry.tag.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			int left = floorMobsLeft();
			if (left > 0) {
				if (age - lastWarn > 40 && source.getAttacker() instanceof ServerPlayerEntity sp) {
					lastWarn = age;
					sp.sendMessage(Text.literal("Страж неуязвим, пока на этаже остались монстры: " + left), true);
					((ServerWorld) getWorld()).spawnParticles(ParticleTypes.ENCHANTED_HIT, getX(), getY() + getHeight() / 2, getZ(), 12, 0.6, 0.8, 0.6, 0.1);
				}
				return false;
			}
		}
		return super.damage(source, amount);
	}

	/** Умение босса зависит от подземелья: у каждого из 7 своё. Раз в ~8 секунд. */
	private void skill(ServerWorld w) {
		Vec3d o = getPos();
		var near = w.getEntitiesByClass(PlayerEntity.class, getBoundingBox().expand(14), e -> e.isAlive() && !e.isSpectator());
		float dmg = (float) getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
		if (kind().equals("slime")) {
			// «Поглощение»: слизь восстанавливает здоровье, бьёт волной и замедляет всех рядом
			heal(getMaxHealth() * 0.03f);
			for (PlayerEntity p : near) {
				if (p.squaredDistanceTo(this) < 196) {
					p.damage(w.getDamageSources().mobAttack(this), dmg * 0.9f);
					Vec3d v = p.getPos().subtract(o).normalize().multiply(1.3);
					p.setVelocity(v.x, 0.5, v.z); p.velocityModified = true;
					p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1));
				}
			}
			w.spawnParticles(ParticleTypes.ITEM_SLIME, o.x, o.y + 2, o.z, 120, 3.0, 2.0, 3.0, 0.1);
			for (int i = 0; i < 60; i++) { double a = i * Math.PI / 30; w.spawnParticles(ParticleTypes.SPLASH, o.x + Math.cos(a) * 12, o.y + 0.3, o.z + Math.sin(a) * 12, 3, 0.2, 0.3, 0.2, 0.05); }
			com.arcanum.magic.Fx.sound(w, o, "entity.slime.squish", 2.0f, 0.5f);
			return;
		}
		switch (dungeon % 7) {
			case 0 -> { // Склеп: призывает скелетов-рыцарей
				for (int i = 0; i < 2 + floor / 30; i++) summon(w, "skeleton_knight");
				w.spawnParticles(ParticleTypes.SOUL, o.x, o.y + 1, o.z, 40, 1.5, 1, 1.5, 0.05);
			}
			case 1 -> { // Шахты: огненное кольцо
				for (PlayerEntity p : near) if (p.squaredDistanceTo(this) < 100) { p.setOnFireFor(5); p.damage(w.getDamageSources().mobAttack(this), dmg * 0.6f); }
				for (int i = 0; i < 48; i++) { double a = i * Math.PI / 24; w.spawnParticles(ParticleTypes.FLAME, o.x + Math.cos(a) * 9, o.y + 0.3, o.z + Math.sin(a) * 9, 2, 0.1, 0.3, 0.1, 0.02); }
			}
			case 2 -> { // Башня: молния в игрока
				for (PlayerEntity p : near) {
					p.damage(w.getDamageSources().mobAttack(this), dmg * 1.1f);
					for (int y = 0; y < 14; y++) w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + y, p.getZ(), 6, 0.15, 0.3, 0.15, 0.1);
				}
			}
			case 3 -> { // Катакомбы: втягивает во тьму
				for (PlayerEntity p : near) {
					Vec3d v = o.subtract(p.getPos()).normalize().multiply(1.2);
					p.setVelocity(v.x, 0.3, v.z); p.velocityModified = true;
					p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 80, 0));
					p.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 100, 0));
				}
				w.spawnParticles(ParticleTypes.SQUID_INK, o.x, o.y + 1, o.z, 60, 2, 1, 2, 0.05);
			}
			case 4 -> { // Чрево дракона: огненное дыхание конусом
				Vec3d f = getRotationVec(1.0f);
				for (int i = 1; i < 14; i++) w.spawnParticles(ParticleTypes.FLAME, o.x + f.x * i, o.y + 1.5, o.z + f.z * i, 8, i * 0.07, 0.3, i * 0.07, 0.02);
				for (PlayerEntity p : near) {
					Vec3d to = p.getPos().subtract(o);
					if (to.lengthSquared() < 196 && to.normalize().dotProduct(new Vec3d(f.x, 0, f.z).normalize()) > 0.6) { p.setOnFireFor(6); p.damage(w.getDamageSources().mobAttack(this), dmg); }
				}
			}
			case 5 -> { // Обитель рыцарей: рывок на цель
				if (getTarget() != null) {
					Vec3d v = getTarget().getPos().subtract(o).normalize().multiply(1.6);
					setVelocity(v.x, 0.3, v.z); velocityModified = true;
					w.spawnParticles(ParticleTypes.CRIT, o.x, o.y + 1, o.z, 30, 0.5, 0.5, 0.5, 0.3);
				}
			}
			default -> { // Бездна: иссушающая аура
				for (PlayerEntity p : near) {
					p.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 120, 1));
					p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1));
				}
				w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, o.x, o.y + 1, o.z, 50, 3, 1, 3, 0.03);
			}
		}
		com.arcanum.magic.Fx.sound(w, o, "entity.wither.spawn", 0.8f, 1.4f);
	}

	private void summon(ServerWorld w, String id) {
		var t = ModEntities.MOB_TYPES.get(id);
		if (t == null) return;
		DungeonMob m = t.create(w);
		if (m == null) return;
		m.refreshPositionAndAngles(getX() + w.random.nextInt(7) - 3, getY(), getZ() + w.random.nextInt(7) - 3, 0, 0);
		m.initialize(w, w.getLocalDifficulty(m.getBlockPos()), net.minecraft.entity.SpawnReason.MOB_SUMMONED, null);
		m.scaleToFloor(Math.max(1, floor / 2));
		m.setPersistent();
		w.spawnEntity(m);
	}

	@Override
	public void onDeath(DamageSource source) {
		super.onDeath(source);
		bar.clearPlayers();
		if (getWorld() instanceof ServerWorld w) DungeonManager.onBossKilled(w, this, dungeon, floor);
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("Floor", floor);
		nbt.putInt("Dungeon", dungeon);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		floor = nbt.getInt("Floor");
		dungeon = nbt.getInt("Dungeon");
		if (hasCustomName()) bar.setName(getDisplayName());
	}
}
