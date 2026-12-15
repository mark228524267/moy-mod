package com.arcanum.gear;

import com.arcanum.ModGear;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.random.Random;

import java.util.List;

/** Случайные свойства оружия трёх редкостей. */
public final class Affixes {
	private static final String KEY = "arc_affix", TIER = "arc_tier";
	private static final String[] IDS = {"fire", "frost", "vampire", "storm", "venom", "wither"};
	private static final String[] NAMES = {"Пламени", "Стужи", "Вампира", "Грозы", "Змея", "Увядания"};
	private static final String[] ABOUT = {"Поджигает цель", "Замедляет цель", "Удар лечит вас",
			"Иногда бьёт молнией", "Отравляет цель", "Накладывает увядание"};
	private static final String[] RANK = {"Редкий", "Эпический", "Легендарный"};
	private static final Formatting[] COLOR = {Formatting.AQUA, Formatting.LIGHT_PURPLE, Formatting.GOLD};

	/** Наделяет оружие свойством. */
	public static ItemStack roll(ItemStack stack, Random r) {
		int affix = r.nextInt(IDS.length);
		int chance = r.nextInt(100);
		int tier = chance < 8 ? 2 : chance < 35 ? 1 : 0;
		NbtCompound nbt = new NbtCompound();
		nbt.putString(KEY, IDS[affix]);
		nbt.putInt(TIER, tier);
		stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
		stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(RANK[tier] + " меч " + NAMES[affix]).formatted(COLOR[tier]));
		stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(
				Text.literal(ABOUT[affix] + " (сила " + (tier + 1) + ")").formatted(Formatting.GRAY))));
		return stack;
	}

	public static ItemStack randomSword(Random r) {
		ItemStack base = r.nextInt(3) == 0 ? new ItemStack(ModGear.SWORDS[r.nextInt(ModGear.SWORDS.length)])
				: new ItemStack(r.nextInt(4) == 0 ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
		return roll(base, r);
	}

	private static void hit(ServerPlayerEntity p, LivingEntity target, String id, int tier) {
		ServerWorld w = p.getServerWorld();
		int time = 60 + tier * 40;
		switch (id) {
			case "fire" -> target.setOnFireFor(3 + tier * 2);
			case "frost" -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, time, tier));
			case "vampire" -> p.heal(1 + tier);
			case "venom" -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, time, tier));
			case "wither" -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, time, tier));
			case "storm" -> {
				if (p.getRandom().nextInt(6 - tier) != 0) return;
				LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
				if (bolt == null) return;
				bolt.refreshPositionAfterTeleport(target.getPos());
				// только вид молнии: урон наносим сами, чтобы не поджечь всё вокруг
				bolt.setCosmetic(true);
				w.spawnEntity(bolt);
				target.damage(w.getDamageSources().indirectMagic(p, p), 6 + tier * 4);
				// обычный удар не должен пропасть из-за неуязвимости после молнии
				target.timeUntilRegen = 0;
			}
			default -> { }
		}
		w.spawnParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY() + 1, target.getZ(), 8 + tier * 6, 0.3, 0.4, 0.3, 0.1);
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (player instanceof ServerPlayerEntity p && !p.isSpectator() && entity instanceof LivingEntity target
					&& target.isAlive() && p.getAttackCooldownProgress(0.5f) > 0.9f) {
				NbtComponent data = p.getStackInHand(hand).get(DataComponentTypes.CUSTOM_DATA);
				if (data != null) {
					NbtCompound nbt = data.copyNbt();
					if (nbt.contains(KEY)) hit(p, target, nbt.getString(KEY), Math.max(0, Math.min(2, nbt.getInt(TIER))));
				}
			}
			return ActionResult.PASS;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Monster && source.getAttacker() instanceof ServerPlayerEntity p && p.getRandom().nextInt(60) == 0) {
				entity.dropStack(randomSword(p.getRandom()));
			}
		});
	}
}
