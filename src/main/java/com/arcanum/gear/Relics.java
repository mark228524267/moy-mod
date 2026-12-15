package com.arcanum.gear;

import com.arcanum.Arcanum;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.random.Random;

import java.util.Set;

/** Артефакты и знаки классов: регистрация и постоянные эффекты. */
public final class Relics {
	public static final Item BOOTS = reg("relic_boots", new RelicItem("Скорость", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item OWL = reg("relic_owl", new RelicItem("Ночное зрение", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item PHOENIX = reg("relic_phoenix", new RelicItem("Защита от огня и лавы", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item HEART = reg("relic_heart", new RelicItem("+4 сердца", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item PEARL = reg("relic_pearl", new RelicItem("Дыхание под водой и быстрое плавание", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item CLOUD = reg("relic_cloud", new RelicItem("Нет урона от падения", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item MAGNET = reg("relic_magnet", new RelicItem("Притягивает выпавшие предметы", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item FANG = reg("relic_fang", new RelicItem("Убийство восстанавливает здоровье", new Item.Settings().maxCount(1).rarity(Rarity.RARE)));
	public static final Item WARRIOR_SIGIL = reg("warrior_sigil", new SigilItem(SigilItem.Kind.WARRIOR, new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
	public static final Item SUMMONER_SIGIL = reg("summoner_sigil", new SigilItem(SigilItem.Kind.SUMMONER, new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));
	public static final Item NECRO_SIGIL = reg("necro_sigil", new SigilItem(SigilItem.Kind.NECRO, new Item.Settings().maxCount(1).rarity(Rarity.UNCOMMON)));

	public static final Item[] ALL = {BOOTS, OWL, PHOENIX, HEART, PEARL, CLOUD, MAGNET, FANG};
	public static final Item[] SIGILS = {WARRIOR_SIGIL, SUMMONER_SIGIL, NECRO_SIGIL};

	private static Item reg(String id, Item item) {
		return Registry.register(Registries.ITEM, Arcanum.id(id), item);
	}

	public static ItemStack random(Random random) {
		return new ItemStack(ALL[random.nextInt(ALL.length)]);
	}

	private static boolean has(ServerPlayerEntity p, Item item) {
		return p.getInventory().containsAny(Set.of(item));
	}

	private static void effect(ServerPlayerEntity p, RegistryEntry<StatusEffect> effect, int duration, int amplifier) {
		p.addStatusEffect(new StatusEffectInstance(effect, duration, amplifier, true, false, true));
	}

	private static void tick(MinecraftServer server) {
		ClassSkills.tick(server);
		if (server.getTicks() % 10 != 0) return;
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			if (!p.isAlive() || p.isSpectator()) continue;
			if (has(p, BOOTS)) effect(p, StatusEffects.SPEED, 60, 0);
			if (has(p, OWL)) effect(p, StatusEffects.NIGHT_VISION, 320, 0);
			if (has(p, PHOENIX)) effect(p, StatusEffects.FIRE_RESISTANCE, 60, 0);
			if (has(p, HEART)) effect(p, StatusEffects.HEALTH_BOOST, 60, 1);
			if (has(p, PEARL)) {
				effect(p, StatusEffects.WATER_BREATHING, 60, 0);
				effect(p, StatusEffects.DOLPHINS_GRACE, 60, 0);
			}
			if (p.getMainHandStack().isOf(WARRIOR_SIGIL)) effect(p, StatusEffects.RESISTANCE, 40, 0);
			if (has(p, MAGNET) && !p.isSneaking()) {
				for (ItemEntity item : p.getServerWorld().getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(7), e -> !e.cannotPickup())) {
					item.requestTeleport(p.getX(), p.getY(), p.getZ());
				}
			}
		}
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Relics::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ClassSkills.reset());
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof WolfEntity wolf) ClassSkills.loaded(wolf);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayerEntity p && source.isIn(DamageTypeTags.IS_FALL) && has(p, CLOUD)));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof Monster) || !(source.getAttacker() instanceof ServerPlayerEntity p)) return;
			if (has(p, FANG)) p.heal(4);
			if (p.getMainHandStack().isOf(NECRO_SIGIL) && p.getRandom().nextInt(4) == 0) ClassSkills.summon(p, 20 * 30, 16);
			// редкая находка с любого монстра
			if (p.getRandom().nextInt(80) == 0) entity.dropStack(random(p.getRandom()));
		});
	}
}
