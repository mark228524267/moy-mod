package com.arcanum.world;

import com.arcanum.ModBlocks;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Открытые игроком путевые камни, перемещение между ними и камни у городских ворот. */
public final class Waystones {
	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
				CommandManager.literal("waystone").then(CommandManager.argument("x", IntegerArgumentType.integer())
						.then(CommandManager.argument("y", IntegerArgumentType.integer())
								.then(CommandManager.argument("z", IntegerArgumentType.integer()).executes(ctx -> {
									travel(ctx.getSource().getPlayerOrThrow(), new BlockPos(
											IntegerArgumentType.getInteger(ctx, "x"),
											IntegerArgumentType.getInteger(ctx, "y"),
											IntegerArgumentType.getInteger(ctx, "z")));
									return 1;
								}))))));
		ServerTickEvents.END_SERVER_TICK.register(Waystones::placeAtCities);
	}

	private static String flag(ServerPlayerEntity p, BlockPos pos) {
		return "wp:" + p.getUuidAsString() + ":" + pos.getX() + ":" + pos.getY() + ":" + pos.getZ();
	}

	private static String name(BlockPos pos) {
		for (int i = 0; i < Cities.COUNT; i++) {
			double dx = pos.getX() - Cities.CITY[i][0], dz = pos.getZ() - Cities.CITY[i][1];
			double r = Cities.WALL[i] + 40;
			if (dx * dx + dz * dz < r * r) return Cities.NAME[i];
		}
		return "Камень " + pos.getX() + " " + pos.getZ();
	}

	public static void use(ServerPlayerEntity p, BlockPos pos) {
		if (p.getServerWorld().getRegistryKey() != World.OVERWORLD) {
			p.sendMessage(Text.literal("Здесь камень молчит."), true);
			return;
		}
		WorldState st = WorldState.get(p.getServer());
		if (!st.has(flag(p, pos))) {
			st.add(flag(p, pos));
			p.sendMessage(Text.literal("[Система] Открыт путевой камень: " + name(pos)).formatted(Formatting.LIGHT_PURPLE), false);
		}
		String prefix = "wp:" + p.getUuidAsString() + ":";
		int count = 0;
		p.sendMessage(Text.literal("Куда переместиться? (нажмите на название)").formatted(Formatting.GOLD), false);
		for (String f : st.withPrefix(prefix)) {
			String[] c = f.substring(prefix.length()).split(":");
			BlockPos to = new BlockPos(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
			if (to.equals(pos)) continue;
			String command = "/waystone " + to.getX() + " " + to.getY() + " " + to.getZ();
			p.sendMessage(Text.literal(" ▶ " + name(to)).styled(s -> s.withColor(Formatting.AQUA)
					.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))), false);
			count++;
		}
		if (count == 0) p.sendMessage(Text.literal("Пока некуда: найдите ещё один камень.").formatted(Formatting.GRAY), false);
	}

	private static void travel(ServerPlayerEntity p, BlockPos to) {
		ServerWorld w = p.getServerWorld();
		WorldState st = WorldState.get(p.getServer());
		if (w.getRegistryKey() != World.OVERWORLD || !st.has(flag(p, to))) return;
		if (BlockPos.findClosest(p.getBlockPos(), 6, 4, b -> w.getBlockState(b).isOf(ModBlocks.WAYSTONE)).isEmpty()) {
			p.sendMessage(Text.literal("Подойдите к путевому камню."), true);
			return;
		}
		w.getChunk(to.getX() >> 4, to.getZ() >> 4);
		if (!w.getBlockState(to).isOf(ModBlocks.WAYSTONE)) {
			p.sendMessage(Text.literal("Этот камень разрушен."), true);
			return;
		}
		BlockPos spot = to.up();
		for (BlockPos side : new BlockPos[]{to.south(), to.north(), to.east(), to.west()}) {
			if (w.getBlockState(side).getCollisionShape(w, side).isEmpty()
					&& w.getBlockState(side.up()).getCollisionShape(w, side.up()).isEmpty()
					&& !w.getBlockState(side.down()).getCollisionShape(w, side.down()).isEmpty()) {
				spot = side;
				break;
			}
		}
		p.teleport(w, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, p.getYaw(), p.getPitch());
		w.playSound(null, spot, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f);
	}

	/** Ставит камень у южных ворот каждого уже построенного города. */
	private static void placeAtCities(MinecraftServer server) {
		if (server.getTicks() % 40 != 0) return;
		ServerWorld ow = server.getOverworld();
		if (!ContinentGenerator.isContinent(ow)) return;
		WorldState st = WorldState.get(server);
		for (int i = 0; i < Cities.COUNT; i++) {
			if (!st.has("city" + i) || st.has("way" + i)) continue;
			int x = Cities.CITY[i][0] + 5, z = Cities.CITY[i][1] + Cities.WALL[i] + 6;
			if (ow.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) continue;
			int y = ow.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			ow.setBlockState(new BlockPos(x, y, z), ModBlocks.WAYSTONE.getDefaultState());
			st.add("way" + i);
		}
	}
}
