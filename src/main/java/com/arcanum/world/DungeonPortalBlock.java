package com.arcanum.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Блок-переход: вход в подземелье (GATE), спуск на этаж ниже (DOWN) и подъём (UP). Работает по ПКМ. */
public class DungeonPortalBlock extends Block {
	public enum Mode { GATE, DOWN, UP }

	private final Mode mode;

	public DungeonPortalBlock(Settings settings, Mode mode) {
		super(settings);
		this.mode = mode;
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && player instanceof ServerPlayerEntity sp) DungeonManager.usePortal(sp, mode, pos);
		return ActionResult.SUCCESS;
	}
}
