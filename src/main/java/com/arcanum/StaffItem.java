package com.arcanum;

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

public class StaffItem extends Item {
	public static final String[] TIERS = {"Деревянный", "Каменный", "Железный", "Золотой", "Алмазный", "Незеритовый"};
	public static final String[] GEMS = {"малый", "средний", "большой"};
	public final int tier; // 0..5

	public StaffItem(int tier, Settings settings) {
		super(settings);
		this.tier = tier;
	}

	public static int gem(ItemStack s) {
		return s.getOrDefault(ModComponents.GEM_SIZE, 1);
	}

	/** Мощность посоха: уровень материала (0..5) + размер камня (1..3) = 1..8. */
	public static int power(ItemStack s) {
		return s.getItem() instanceof StaffItem st ? st.tier + gem(s) : 0;
	}

	/** Максимальный уровень заклинаний с этим посохом: 1 (без посоха) .. 4 (усиленная форма). */
	public static int levelCap(ItemStack s) {
		int p = power(s);
		return p >= 7 ? 4 : p >= 5 ? 3 : p >= 3 ? 2 : 1;
	}

	@Override
	public boolean hasGlint(ItemStack stack) {
		return gem(stack) >= 3;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (!world.isClient && user instanceof ServerPlayerEntity sp) {
			com.arcanum.magic.MagicManager.cast(sp, 0);
		}
		return TypedActionResult.success(user.getStackInHand(hand));
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext ctx, List<Text> tip, TooltipType type) {
		int g = gem(stack);
		tip.add(Text.literal("Магокамень: " + GEMS[g - 1]).formatted(Formatting.LIGHT_PURPLE));
		tip.add(Text.literal("Мощность: " + power(stack)).formatted(Formatting.AQUA));
		tip.add(Text.literal("Макс. уровень заклинаний: " + levelCap(stack)
				+ (levelCap(stack) == 4 ? " (усиленная форма)" : "")).formatted(Formatting.GOLD));
		tip.add(Text.literal("ПКМ — заклинание из слота 1 (клавиша Z)").formatted(Formatting.GRAY));
	}
}
