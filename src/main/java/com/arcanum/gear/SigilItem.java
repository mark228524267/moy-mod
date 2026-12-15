package com.arcanum.gear;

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

/** Знак класса: ПКМ — первое умение, Shift+ПКМ — второе. */
public class SigilItem extends Item {
	public enum Kind { WARRIOR, SUMMONER, NECRO }

	private final Kind kind;

	public SigilItem(Kind kind, Settings settings) {
		super(settings);
		this.kind = kind;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (!world.isClient && user instanceof ServerPlayerEntity p) {
			int cooldown = ClassSkills.use(p, kind, p.isSneaking());
			p.getItemCooldownManager().set(this, cooldown);
		}
		return TypedActionResult.success(stack, world.isClient);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		String[] lines = switch (kind) {
			case WARRIOR -> new String[]{"ПКМ: вихрь — удар по всем вокруг", "Shift+ПКМ: рывок вперёд", "В руке: сопротивление урону"};
			case SUMMONER -> new String[]{"ПКМ: призыв волков-духов на минуту", "Shift+ПКМ: натравить стаю на врага рядом", "С 15 уровня волков четыре"};
			case NECRO -> new String[]{"ПКМ: похищение жизни у врагов вокруг", "Shift+ПКМ: проклятие увядания", "В руке: убитые могут стать слугами"};
		};
		for (String line : lines) tooltip.add(Text.literal(line).formatted(Formatting.GRAY));
	}
}
