package com.arcanum.mob;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.world.World;

/** Голубой гелевый слайм: делится на мелких, как обычный слайм, но живёт только в подземельях. */
public class GelSlimeEntity extends SlimeEntity {
	public GelSlimeEntity(EntityType<? extends SlimeEntity> type, World world) {
		super(type, world);
	}
}
