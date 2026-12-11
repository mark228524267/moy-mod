package com.arcanum.gear;

import java.util.List;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;

/**
 * Мечи Arcanum с особыми эффектами (в отличие от ванильных, которые просто бьют).
 * 0 сталь — Ржавый укус, 1 рыцарский — Таран, 2 мифрил — Громовой клинок, 3 лунный — Лунный вампиризм, 4 королевский — Королевское пламя.
 */
public class ArcanumSword extends SwordItem {
	public static final String[] NAME = {"Ржавый укус", "Рыцарский таран", "Громовой клинок", "Лунный вампиризм", "Королевское пламя"};
	public static final String[] INFO = {
			"Враг слабеет: -урон на 4 сек.",
			"Отбрасывает врага и замедляет его",
			"Каждый удар бьёт магией +3 урона",
			"Лечит вас на 2 HP, враг начинает светиться",
			"Поджигает и бьёт всех вокруг цели магией"};
	private final int kind;

	public ArcanumSword(ToolMaterial material, int kind, Item.Settings settings) {
		super(material, settings);
		this.kind = kind;
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		boolean r = super.postHit(stack, target, attacker);
		if (!(attacker.getWorld() instanceof ServerWorld w)) return r;
		switch (kind) {
			case 0 -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 80, 0), attacker);
			case 1 -> {
				target.takeKnockback(0.9, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 50, 1), attacker);
			}
			case 2 -> {
				target.damage(attacker.getDamageSources().magic(), 3.0f);
				w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getBodyY(0.5), target.getZ(), 14, 0.3, 0.5, 0.3, 0.2);
			}
			case 3 -> {
				attacker.heal(2.0f);
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0), attacker);
				w.spawnParticles(ParticleTypes.END_ROD, target.getX(), target.getBodyY(0.5), target.getZ(), 8, 0.3, 0.5, 0.3, 0.05);
			}
			case 4 -> {
				target.setFireTicks(100);
				Box box = target.getBoundingBox().expand(3.0);
				for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, box, x -> x != attacker && x != target && x.isAlive())) {
					e.damage(attacker.getDamageSources().magic(), 4.0f);
					e.setFireTicks(60);
				}
				w.spawnParticles(ParticleTypes.FLAME, target.getX(), target.getBodyY(0.5), target.getZ(), 24, 0.6, 0.5, 0.6, 0.05);
			}
			default -> {}
		}
		return r;
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
		super.appendTooltip(stack, context, tooltip, type);
		tooltip.add(Text.literal(NAME[kind]).formatted(Formatting.GOLD));
		tooltip.add(Text.literal(INFO[kind]).formatted(Formatting.GRAY));
	}
}
