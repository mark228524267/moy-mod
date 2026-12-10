package com.arcanum.magic;

import com.arcanum.ModItems;
import com.arcanum.mob.CitizenEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Торговля и задания: проверяет, что игрок стоит рядом с подходящим NPC, и выполняет действие. */
public final class Economy {
	private static boolean near(ServerPlayerEntity p, String role) {
		return !p.getServerWorld().getEntitiesByClass(CitizenEntity.class, p.getBoundingBox().expand(8), e -> e.role().equals(role)).isEmpty();
	}

	public static void handle(ServerPlayerEntity p, String action, String arg) {
		switch (action) {
			case "quest_take" -> { if ((arg.equals("citizen") || arg.equals("king")) && near(p, arg)) Quests.take(p, arg); }
			case "quest_turn" -> { if (near(p, "citizen") || near(p, "king")) Quests.turnIn(p); }
			case "quest_drop" -> Quests.drop(p);
			case "buy" -> buy(p, arg);
			case "sell" -> sell(p);
			default -> { }
		}
	}

	private static void buy(ServerPlayerEntity p, String id) {
		Shop.Entry e = Shop.find(id);
		if (e == null || !near(p, e.role())) return;
		PlayerMagic m = MagicManager.data(p);
		if (m.gold < e.price()) { p.sendMessage(Text.literal("Не хватает золота: нужно " + e.price()).formatted(Formatting.RED), true); return; }
		m.gold -= e.price();
		p.giveItemStack(e.stack().get());
		MagicManager.markDirty(p);
		MagicManager.sync(p);
		p.sendMessage(Text.literal("Куплено: " + e.name()).formatted(Formatting.GREEN), true);
	}

	private static void sell(ServerPlayerEntity p) {
		if (!near(p, "merchant")) return;
		int total = 0;
		for (int i = 0; i < p.getInventory().size(); i++) {
			ItemStack s = p.getInventory().getStack(i);
			int price = s.isOf(ModItems.SMALL_MAGESTONE) ? 40 : s.isOf(ModItems.MEDIUM_MAGESTONE) ? 160 : s.isOf(ModItems.LARGE_MAGESTONE) ? 600 : 0;
			if (price > 0) {
				total += price * s.getCount();
				s.setCount(0);
			}
		}
		if (total == 0) { p.sendMessage(Text.literal("У вас нет магокамней на продажу").formatted(Formatting.YELLOW), true); return; }
		MagicManager.addGold(p, total);
		p.sendMessage(Text.literal("Продано магокамней на " + total + " золота").formatted(Formatting.GOLD), true);
	}
}
