package com.arcanum.gear;

import com.arcanum.ModGear;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

/** Бонусы полных комплектов брони: раз в секунду продлеваем эффекты тем, кто надел все 4 детали. */
public final class GearEffects {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTicks() % 20 != 0) return;
			for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
				for (int s = 0; s < 3; s++) if (wearsFull(p, s)) apply(p, s);
			}
		});
	}

	private static boolean wearsFull(PlayerEntity p, int set) {
		for (int i = 0; i < 4; i++) {
			ItemStack st = p.getEquippedStack(SLOTS[i]);
			if (st.getItem() != ModGear.ARMOR[set][i]) return false;
		}
		return true;
	}

	private static void eff(PlayerEntity p, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> e, int amp) {
		p.addStatusEffect(new StatusEffectInstance(e, 60, amp, true, false, true));
	}

	private static void apply(PlayerEntity p, int set) {
		switch (set) {
			case 0 -> eff(p, StatusEffects.RESISTANCE, 0);
			case 1 -> { eff(p, StatusEffects.SPEED, 0); eff(p, StatusEffects.JUMP_BOOST, 0); }
			case 2 -> { eff(p, StatusEffects.REGENERATION, 0); eff(p, StatusEffects.FIRE_RESISTANCE, 0); eff(p, StatusEffects.RESISTANCE, 0); }
			default -> {}
		}
	}

	private GearEffects() {}
}
