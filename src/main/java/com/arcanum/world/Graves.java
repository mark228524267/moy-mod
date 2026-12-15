package com.arcanum.world;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;

/** При смерти вещи не разлетаются, а складываются в две бочки на месте гибели. */
public final class Graves {
	public static void register() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayerEntity player) bury(player);
			return true;
		});
	}

	private static void bury(ServerPlayerEntity player) {
		ServerWorld world = player.getServerWorld();
		if (world.getGameRules().getBoolean(GameRules.KEEP_INVENTORY)) return;
		// с тотемом игрок может выжить
		if (player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING) || player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
		PlayerInventory inv = player.getInventory();
		if (inv.isEmpty()) return;
		BlockPos base = findPlace(world, player.getBlockPos());
		if (base == null) return;

		BlockPos[] spots = {base, base.up()};
		for (BlockPos spot : spots) world.setBlockState(spot, Blocks.BARREL.getDefaultState());
		if (!(world.getBlockEntity(spots[0]) instanceof BarrelBlockEntity first)
				|| !(world.getBlockEntity(spots[1]) instanceof BarrelBlockEntity second)) return;

		int n = 0;
		for (int i = 0; i < inv.size() && n < 54; i++) {
			ItemStack stack = inv.getStack(i);
			if (stack.isEmpty()) continue;
			if (EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.PREVENT_EQUIPMENT_DROP)) continue;
			ItemStack moved = inv.removeStack(i);
			if (n < 27) first.setStack(n, moved);
			else second.setStack(n - 27, moved);
			n++;
		}
		first.markDirty();
		second.markDirty();
		player.sendMessage(Text.literal("§d[Система] §fВаши вещи сохранены в бочках: "
				+ base.getX() + " " + base.getY() + " " + base.getZ()), false);
	}

	private static BlockPos findPlace(ServerWorld world, BlockPos from) {
		int y = Math.max(world.getBottomY() + 1, Math.min(from.getY(), world.getTopY() - 3));
		BlockPos start = new BlockPos(from.getX(), y, from.getZ());
		for (int up = 0; up <= 6; up++) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					BlockPos pos = start.add(dx, up, dz);
					if (world.getBlockState(pos).isReplaceable() && world.getBlockState(pos.up()).isReplaceable()) return pos;
				}
			}
		}
		return null;
	}
}
