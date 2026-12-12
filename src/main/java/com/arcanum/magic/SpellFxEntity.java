package com.arcanum.magic;

import com.arcanum.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Визуальный эффект заклинания: сам не наносит урон, а рисуется на клиенте настоящей светящейся моделью —
 * шар, струя воды, молния, луч, вращающийся магический круг или ударная волна.
 */
public class SpellFxEntity extends Entity {
	public static final int ORB = 0, STREAM = 1, BEAM = 2, CIRCLE = 3, SHOCK = 4;

	private static final TrackedData<Integer> KIND = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> COLOR = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> STYLE = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Integer> LIFE = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.INTEGER);
	private static final TrackedData<Float> SIZE = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Float> VX = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Float> VY = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.FLOAT);
	private static final TrackedData<Float> VZ = DataTracker.registerData(SpellFxEntity.class, TrackedDataHandlerRegistry.FLOAT);

	/** Возраст в тиках (считается и на сервере, и на клиенте — для анимации). */
	public int fxAge = 0;

	public SpellFxEntity(EntityType<? extends SpellFxEntity> type, World world) {
		super(type, world);
		this.noClip = true;
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder b) {
		b.add(KIND, ORB);
		b.add(COLOR, 0xFFFFFF);
		b.add(STYLE, 0);
		b.add(LIFE, 20);
		b.add(SIZE, 1.0f);
		b.add(VX, 0f);
		b.add(VY, 1f);
		b.add(VZ, 0f);
	}

	public int kind() { return dataTracker.get(KIND); }
	public int color() { return dataTracker.get(COLOR); }
	public int style() { return dataTracker.get(STYLE); }
	public int life() { return dataTracker.get(LIFE); }
	public float size() { return dataTracker.get(SIZE); }
	public Vec3d vec() { return new Vec3d(dataTracker.get(VX), dataTracker.get(VY), dataTracker.get(VZ)); }

	@Override
	public void tick() {
		super.tick();
		fxAge++;
		if (!getWorld().isClient && fxAge >= life()) discard();
	}

	@Override public boolean shouldRender(double distance) { return true; }
	@Override public boolean shouldSave() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override protected void readCustomDataFromNbt(NbtCompound nbt) { }
	@Override protected void writeCustomDataToNbt(NbtCompound nbt) { }

	/** Создаёт эффект в мире. vec: направление/нормаль/смещение конца (зависит от вида). */
	public static SpellFxEntity spawn(ServerWorld w, int kind, Vec3d pos, int rgb, float size, int life, int style, Vec3d vec) {
		SpellFxEntity e = ModEntities.SPELL_FX.create(w);
		if (e == null) return null;
		e.setPosition(pos.x, pos.y, pos.z);
		e.dataTracker.set(KIND, kind);
		e.dataTracker.set(COLOR, rgb & 0xFFFFFF);
		e.dataTracker.set(STYLE, style);
		e.dataTracker.set(LIFE, Math.max(2, life));
		e.dataTracker.set(SIZE, size);
		if (vec != null) {
			e.dataTracker.set(VX, (float) vec.x);
			e.dataTracker.set(VY, (float) vec.y);
			e.dataTracker.set(VZ, (float) vec.z);
		}
		w.spawnEntity(e);
		return e;
	}
}
