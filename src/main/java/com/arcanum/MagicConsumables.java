package com.arcanum;

import com.arcanum.magic.MagicManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

/** Предметы с действием при ПКМ: эликсиры маны, кошельки с золотом, карта материка. */
public final class MagicConsumables {
	public static class ManaElixir extends Item {
		private final int mana;
		public ManaElixir(int mana, Settings s) { super(s); this.mana = mana; }

		@Override
		public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
			ItemStack st = user.getStackInHand(hand);
			if (!world.isClient && user instanceof ServerPlayerEntity sp) {
				MagicManager.addMana(sp, mana);
				if (!sp.isCreative()) st.decrement(1);
				sp.getItemCooldownManager().set(this, 20);
				return TypedActionResult.success(st);
			}
			return TypedActionResult.consume(st);
		}

		@Override
		public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tip, TooltipType type) {
			tip.add(Text.literal("Восстанавливает " + mana + " маны").formatted(Formatting.AQUA));
		}
	}

	public static class GoldPouch extends Item {
		private final int gold;
		public GoldPouch(int gold, Settings s) { super(s); this.gold = gold; }

		@Override
		public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
			ItemStack st = user.getStackInHand(hand);
			if (!world.isClient && user instanceof ServerPlayerEntity sp) {
				MagicManager.addGold(sp, gold);
				if (!sp.isCreative()) st.decrement(1);
				sp.sendMessage(Text.literal("+" + gold + " золота").formatted(Formatting.GOLD), true);
				return TypedActionResult.success(st);
			}
			return TypedActionResult.consume(st);
		}

		@Override
		public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tip, TooltipType type) {
			tip.add(Text.literal("ПКМ — получить " + gold + " золота").formatted(Formatting.GOLD));
		}
	}

	public static class MapItem extends Item {
		public MapItem(Settings s) { super(s); }

		@Override
		public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
			if (!world.isClient && user instanceof ServerPlayerEntity sp) {
				ServerPlayNetworking.send(sp, new com.arcanum.net.OpenScreenPayload("map"));
			}
			return TypedActionResult.success(user.getStackInHand(hand));
		}

		@Override
		public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tip, TooltipType type) {
			tip.add(Text.literal("Старая карта материка. ПКМ — развернуть.").formatted(Formatting.GOLD));
		}
	}
}
