package com.arcanum.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.text.Text;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;

/** События мира: строительство городов и входов в подземелья рядом с игроком, дороги, стартовая точка. */
public final class WorldEvents {
	private static final int SPAWN_CITY = 0;

	/** /arcanum city N, /arcanum gate N (N = 1..12): ставит постройку в очередь (если ещё нет) и переносит к городу или пирамиде-входу. */
	private static void register() {
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
			for (String kind : new String[]{"city", "gate"}) {
				dispatcher.register(net.minecraft.server.command.CommandManager.literal("arcanum").then(
						net.minecraft.server.command.CommandManager.literal(kind).then(
								net.minecraft.server.command.CommandManager.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, Cities.COUNT))
										.executes(ctx -> {
											ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
											int i = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "n") - 1;
											ServerWorld ow = ctx.getSource().getServer().getOverworld();
											WorldState st = WorldState.get(ctx.getSource().getServer());
											int[] c = kind.equals("city") ? Cities.CITY[i] : Cities.GATE[i];
											int tx = c[0], tz = c[1] + (kind.equals("city") ? Cities.WALL[i] + 14 : 20);
											if (kind.equals("city") && !st.has("city" + i)) BuildQueue.enqueue(true, i);
											if (kind.equals("gate") && !st.has("gate" + i)) BuildQueue.enqueue(false, i);
											ow.getChunk(tx >> 4, tz >> 4);
											int y = ow.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, tx, tz);
											p.teleport(ow, tx + 0.5, y, tz + 0.5, 0, 0);
											ctx.getSource().sendFeedback(() -> Text.literal(kind.equals("city") ? Cities.NAME[i] : Cities.DUNGEON[i]), false);
											return 1;
										}))));
			}
		});
	}

	public static void init() {
		register();
		ServerLifecycleEvents.SERVER_STARTED.register(WorldEvents::onStart);
		ServerTickEvents.END_SERVER_TICK.register(WorldEvents::tick);
		ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
			try { Roads.apply(world, chunk); } catch (Throwable t) { t.printStackTrace(); }
		});
	}

	private static void onStart(MinecraftServer server) {
		ServerWorld ow = server.getOverworld();
		BuildQueue.reset();
		if (!ContinentGenerator.isContinent(ow)) return;
		// чанки, принудительно загруженные недостроенной постройкой до вылета, отпускаем
		for (Object o : ow.getForcedChunks().toArray()) {
			ChunkPos cp = new ChunkPos((Long) o);
			ow.setChunkForced(cp.x, cp.z, false);
		}
		// мир заканчивается там, где заканчивается карта
		ow.getWorldBorder().setCenter(0.0, 0.0);
		ow.getWorldBorder().setSize(ContinentTerrain.MAP_HALF * 2.0);
		WorldState st = WorldState.get(server);
		if (!st.has("city" + SPAWN_CITY)) BuildQueue.enqueue(true, SPAWN_CITY);
		if (st.has("spawn2")) return;
		st.add("spawn2");
		// старт — снаружи южных ворот столицы, на дороге
		int x = Cities.CITY[SPAWN_CITY][0], z = Cities.CITY[SPAWN_CITY][1] + Cities.WALL[SPAWN_CITY] + 25;
		ow.getChunk(x >> 4, z >> 4);
		int y = ow.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z);
		ow.setSpawnPos(new BlockPos(x, y, z), 0.0f);
	}

	private static void tick(MinecraftServer server) {
		ServerWorld ow = server.getOverworld();
		if (!ContinentGenerator.isContinent(ow)) return;
		BuildQueue.tick(server);
		if (server.getTicks() % 20 != 0) return;
		WorldState st = WorldState.get(server);
		for (ServerPlayerEntity p : ow.getPlayers()) {
			for (int i = 0; i < Cities.COUNT; i++) {
				double cr = Cities.WALL[i] + 180, gr = 200;
				if (!st.has("city" + i) && d2(p, Cities.CITY[i]) < cr * cr) {
					if (!BuildQueue.pending(true, i)) p.sendMessage(Text.literal("Впереди — " + Cities.NAME[i]).formatted(Formatting.GOLD), true);
					BuildQueue.enqueue(true, i);
				}
				if (!st.has("gate" + i) && d2(p, Cities.GATE[i]) < gr * gr) BuildQueue.enqueue(false, i);
			}
		}
	}

	private static double d2(ServerPlayerEntity p, int[] c) {
		double dx = p.getX() - c[0], dz = p.getZ() - c[1];
		return dx * dx + dz * dz;
	}
}
