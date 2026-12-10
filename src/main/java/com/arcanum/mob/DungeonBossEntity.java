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

/** Босс этажа подземелья: сила растёт с номером этажа; периодически бьёт по площади. */
public class DungeonBossEntity extends DungeonMob {
	private int floor = 1, dungeon = 0;
	private final ServerBossBar bar = new ServerBossBar(Text.literal("Страж"), BossBar.Color.RED, BossBar.Style.NOTCHED_10);

	public DungeonBossEntity(EntityType<? extends DungeonBossEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	public void setup(int dungeon, int floor) {
		this.dungeon = dungeon;
		this.floor = floor;
		set(EntityAttributes.GENERIC_MAX_HEALTH, 150 + 55.0 * floor);
		set(EntityAttributes.GENERIC_ATTACK_DAMAGE, 6 + 0.9 * floor);
		set(EntityAttributes.GENERIC_ARMOR, Math.min(30.0, 4 + floor * 0.3));
		set(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.28);
		set(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.9);
		setHealth(getMaxHealth());
		String title = floor % 10 == 0 ? "Властелин " : "Страж ";
		setCustomName(Text.literal(title + floor + "-го этажа"));
		setCustomNameVisible(true);
		bar.setName(getDisplayName());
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
		if (age % 100 == 0 && getTarget() != null && getWorld() instanceof ServerWorld w) {
			Vec3d o = getPos();
			for (PlayerEntity p : w.getEntitiesByClass(PlayerEntity.class, getBoundingBox().expand(7), e -> true)) {
				p.damage(w.getDamageSources().mobAttack(this), (float) (getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 0.8));
				p.takeKnockback(1.2, o.x - p.getX(), o.z - p.getZ());
				p.velocityModified = true;
			}
			w.spawnParticles(ParticleTypes.EXPLOSION, o.x, o.y + 0.5, o.z, 6, 2.5, 0.2, 2.5, 0);
		}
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
