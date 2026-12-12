package com.arcanum.magic;

import com.arcanum.mob.CitizenEntity;
import com.arcanum.mob.DungeonBossEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;

/** Уровни у всех персонажей: у игрока это его уровень опыта, у остальных — по здоровью, урону и броне. */
public final class Levels {
	private Levels() {}

	private static double attr(LivingEntity e, RegistryEntry<EntityAttribute> a) {
		EntityAttributeInstance i = e.getAttributeInstance(a);
		return i == null ? 0 : i.getValue();
	}

	public static int of(LivingEntity e) {
		if (e instanceof PlayerEntity p) return p.experienceLevel;
		if (e instanceof DungeonBossEntity b && b.kind().equals("slime")) return 5000; // слизь 50 этажа: выглядит безобидно, но сильнее всех
		double power = e.getMaxHealth() + 6 * attr(e, EntityAttributes.GENERIC_ATTACK_DAMAGE) + 3 * attr(e, EntityAttributes.GENERIC_ARMOR);
		return Math.max(1, (int) (power / 8));
	}

	/** Сколько опыта получает игрок уровня playerLevel за убийство существа уровня victimLevel. */
	public static int xpFor(int victimLevel, int playerLevel, double mult) {
		double f = victimLevel >= playerLevel ? 1 + 0.15 * Math.min(10, victimLevel - playerLevel) : Math.max(0.1, 1 + 0.12 * (victimLevel - playerLevel));
		return (int) Math.max(1, Math.min(100000, Math.round(victimLevel * 4 * f * mult)));
	}

	/** Подпись над головой: «Имя [Ур. N]». */
	public static void tag(MobEntity m) {
		m.setCustomName(Text.empty().append(m.getType().getName()).append(" [Ур. " + of(m) + "]"));
		m.setCustomNameVisible(true);
	}

	/** При появлении подписывает монстров и жителей их уровнем (кроме уже названных). */
	public static void tagOnLoad(net.minecraft.entity.Entity e) {
		if (e instanceof MobEntity m && !m.hasCustomName() && (m instanceof HostileEntity || m instanceof CitizenEntity)) tag(m);
	}
}
