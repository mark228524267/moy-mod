package com.arcanum.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Ядро испытания: у подножия башни — вход, в центре каждого этажа — старт испытания и подъём. */
public class TrialCoreBlock extends Block {
	public TrialCoreBlock(Settings settings) { super(settings); }

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && player instanceof ServerPlayerEntity sp) Tower.use(sp, pos);
		return ActionResult.SUCCESS;
	}
}
