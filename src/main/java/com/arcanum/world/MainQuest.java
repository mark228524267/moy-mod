package com.arcanum.world;

import com.arcanum.magic.MagicManager;
import com.arcanum.magic.PlayerMagic;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

/** Главный квест: цепочка целей, проводящая по Башне и чудесам света. */
public final class MainQuest {
	private static final String[] GOALS = {
			"Откройте путевой камень у ворот города",
			"Пройдите 1-й этаж Башни (-627, -175)",
			"Найдите Древо мира (-887, 65)",
			"Пройдите 5-й этаж Башни",
			"Поднимитесь на Острова (-857, 305)",
			"Пройдите 10-й этаж Башни",
			"Убейте Владыку цитадели (-377, -140)",
			"Пройдите 25-й этаж Башни",
			"Покорите 50-й этаж Башни"};

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(MainQuest::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.getCustomName() == null || !entity.getCustomName().getString().equals("Владыка цитадели")) return;
			if (!(entity.getWorld() instanceof ServerWorld w)) return;
			WorldState st = WorldState.get(w.getServer());
			// засчитываем всем, кто участвовал в бою рядом
			for (ServerPlayerEntity p : w.getPlayers()) {
				if (p.squaredDistanceTo(entity) < 48 * 48) st.add("mqv:" + p.getUuidAsString() + ":overlord");
			}
		});
	}

	private static boolean done(WorldState st, ServerPlayerEntity p, int i) {
		String id = p.getUuidAsString();
		return switch (i) {
			case 0 -> !st.withPrefix("wp:" + id + ":").isEmpty();
			case 1 -> st.has("tc:" + id + ":1");
			case 2 -> st.has("mqv:" + id + ":tree");
			case 3 -> st.has("tc:" + id + ":5");
			case 4 -> st.has("mqv:" + id + ":islands");
			case 5 -> st.has("tc:" + id + ":10");
			case 6 -> st.has("mqv:" + id + ":overlord");
			case 7 -> st.has("tc:" + id + ":25");
			default -> st.has("tc:" + id + ":50");
		};
	}

	/** Текущая цель для панели на экране. */
	public static String describe(ServerPlayerEntity p) {
		WorldState st = WorldState.get(p.getServer());
		for (int i = 0; i < GOALS.length; i++) {
			if (!st.has("mqr:" + p.getUuidAsString() + ":" + i)) return GOALS[i];
		}
		return "Все испытания пройдены!";
	}

	private static boolean near(ServerPlayerEntity p, int x, int z, int radius) {
		double dx = p.getX() - x, dz = p.getZ() - z;
		return dx * dx + dz * dz < radius * radius;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTicks() % 40 != 0 || !ContinentGenerator.isContinent(server.getOverworld())) return;
		WorldState st = WorldState.get(server);
		int cx = Cities.CITY[0][0], cz = Cities.CITY[0][1];
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			String id = p.getUuidAsString();
			if (p.getWorld().getRegistryKey() == World.OVERWORLD) {
				if (near(p, cx - 260, cz, 25)) st.add("mqv:" + id + ":tree");
				if (p.getY() >= 150 && near(p, cx - 230, cz + 240, 50)) st.add("mqv:" + id + ":islands");
			}
			// награда за каждую цель по порядку
			for (int i = 0; i < GOALS.length; i++) {
				if (st.has("mqr:" + id + ":" + i)) continue;
				if (!done(st, p, i)) break;
				st.add("mqr:" + id + ":" + i);
				PlayerMagic m = MagicManager.data(p);
				m.gold += 100 * (i + 1);
				m.points += 3 + i;
				MagicManager.markDirty(p);
				MagicManager.sync(p);
				p.sendMessage(Text.literal("[Квест] Выполнено: " + GOALS[i] + ". +" + 100 * (i + 1) + " золота, +" + (3 + i) + " очк.")
						.formatted(Formatting.GOLD), false);
				p.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 1.0f);
			}
		}
	}
}
