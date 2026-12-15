package com.arcanum.world;

import com.arcanum.magic.MagicManager;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Раса выбирается один раз: щелчком по строке в чате или командой /race. */
public final class Races {
	private static final String[] IDS = {"human", "elf", "dwarf", "demon"};
	private static final String[] NAMES = {"Человек", "Эльф", "Гном", "Демон"};
	private static final String[] ABOUT = {"+10 очков навыков сразу", "скорость и ночное зрение",
			"быстрая добыча и стойкость", "сила и защита от огня"};

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
				CommandManager.literal("race")
						.executes(ctx -> { offer(ctx.getSource().getPlayerOrThrow()); return 1; })
						.then(CommandManager.argument("id", StringArgumentType.word()).executes(ctx -> {
							choose(ctx.getSource().getPlayerOrThrow(), StringArgumentType.getString(ctx, "id"));
							return 1;
						}))));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (race(WorldState.get(server), handler.player) < 0) offer(handler.player);
		});
		ServerTickEvents.END_SERVER_TICK.register(Races::tick);
	}

	private static int race(WorldState st, ServerPlayerEntity p) {
		for (int i = 0; i < IDS.length; i++) {
			if (st.has("race:" + p.getUuidAsString() + ":" + IDS[i])) return i;
		}
		return -1;
	}

	private static void offer(ServerPlayerEntity p) {
		int mine = race(WorldState.get(p.getServer()), p);
		if (mine >= 0) {
			p.sendMessage(Text.literal("Ваша раса: " + NAMES[mine] + " (" + ABOUT[mine] + ")").formatted(Formatting.GOLD), false);
			return;
		}
		p.sendMessage(Text.literal("[Система] Кем вы переродились? Выбор один раз (откройте чат и нажмите):")
				.formatted(Formatting.LIGHT_PURPLE), false);
		for (int i = 0; i < IDS.length; i++) {
			String command = "/race " + IDS[i];
			p.sendMessage(Text.literal(" ▶ " + NAMES[i] + " — " + ABOUT[i]).styled(s -> s.withColor(Formatting.AQUA)
					.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))), false);
		}
	}

	private static void choose(ServerPlayerEntity p, String id) {
		WorldState st = WorldState.get(p.getServer());
		if (race(st, p) >= 0) { offer(p); return; }
		for (int i = 0; i < IDS.length; i++) {
			if (!IDS[i].equals(id)) continue;
			st.add("race:" + p.getUuidAsString() + ":" + id);
			if (i == 0) {
				MagicManager.data(p).points += 10;
				MagicManager.markDirty(p);
				MagicManager.sync(p);
			}
			p.sendMessage(Text.literal("[Система] Вы переродились: " + NAMES[i]).formatted(Formatting.GOLD), false);
			return;
		}
		offer(p);
	}

	private static void effect(ServerPlayerEntity p, RegistryEntry<StatusEffect> effect, int duration) {
		p.addStatusEffect(new StatusEffectInstance(effect, duration, 0, true, false, true));
	}

	private static void tick(MinecraftServer server) {
		if (server.getTicks() % 20 != 0) return;
		WorldState st = WorldState.get(server);
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			if (!p.isAlive()) continue;
			switch (race(st, p)) {
				case 1 -> { effect(p, StatusEffects.SPEED, 60); effect(p, StatusEffects.NIGHT_VISION, 320); }
				case 2 -> { effect(p, StatusEffects.HASTE, 60); effect(p, StatusEffects.RESISTANCE, 60); }
				case 3 -> { effect(p, StatusEffects.STRENGTH, 60); effect(p, StatusEffects.FIRE_RESISTANCE, 60); }
				default -> { }
			}
		}
	}
}
