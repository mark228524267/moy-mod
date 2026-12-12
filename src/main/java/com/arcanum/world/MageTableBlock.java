package com.arcanum.world;

import com.arcanum.ModItems;
import com.arcanum.magic.Fx;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Стол мага: ПКМ — начертить магический круг (1 бумага + 1 чернильный мешок = 1 круг); Shift+ПКМ — начертить сразу все. */
public class MageTableBlock extends Block {
	public MageTableBlock(Settings settings) { super(settings); }

	private static int count(PlayerEntity p, Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().size(); i++) {
			ItemStack s = p.getInventory().getStack(i);
			if (s.isOf(item)) n += s.getCount();
		}
		return n;
	}

	private static void take(PlayerEntity p, Item item, int n) {
		for (int i = 0; i < p.getInventory().size() && n > 0; i++) {
			ItemStack s = p.getInventory().getStack(i);
			if (!s.isOf(item)) continue;
			int k = Math.min(n, s.getCount());
			s.decrement(k);
			n -= k;
		}
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world.isClient || !(world instanceof ServerWorld w) || !(player instanceof ServerPlayerEntity sp)) return ActionResult.SUCCESS;
		boolean cr = player.isCreative();
		int can = cr ? 64 : Math.min(count(player, Items.PAPER), count(player, Items.INK_SAC));
		if (can < 1) {
			sp.sendMessage(Text.literal("Стол мага: нужны бумага и чернильный мешок — на столе вы начертите магический круг для заклинаний школы «Круги».").formatted(Formatting.GRAY), true);
			return ActionResult.SUCCESS;
		}
		int n = player.isSneaking() ? Math.min(can, 64) : 1;
		if (!cr) { take(player, Items.PAPER, n); take(player, Items.INK_SAC, n); }
		player.getInventory().offerOrDrop(new ItemStack(ModItems.CIRCLE_SCROLL, n));
		Vec3d top = Vec3d.ofCenter(pos).add(0, 0.6, 0);
		Fx.circleFlat(w, 0xFF3D5A, top, 1.4, world.getTime() * 0.1);
		w.spawnParticles(ParticleTypes.ENCHANT, top.x, top.y + 0.4, top.z, 30, 0.4, 0.4, 0.4, 0.5);
		Fx.sound(w, top, "block.enchantment_table.use", 1.0f, 1.2f);
		sp.sendMessage(Text.literal("Начертано кругов: " + n).formatted(Formatting.RED), true);
		return ActionResult.SUCCESS;
	}
}
