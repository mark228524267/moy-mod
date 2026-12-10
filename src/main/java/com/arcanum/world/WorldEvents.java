package com.arcanum.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/** События мира: строительство городов и входов в подземелья рядом с игроком, дороги, стартовая точка. */
public final class WorldEvents {
	private static final int SPAWN_CITY = 5;

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(WorldEvents::onStart);
		ServerTickEvents.END_SERVER_TICK.register(WorldEvents::tick);
		ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
			try { Roads.apply(world, chunk); } catch (Throwable t) { t.printStackTrace(); }
		});
	}

	private static void onStart(MinecraftServer server) {
		ServerWorld ow = server.getOverworld();
		if (!ContinentGenerator.isContinent(ow)) return;
		WorldState st = WorldState.get(server);
		if (st.has("spawn")) return;
		st.add("spawn");
		if (!st.has("city" + SPAWN_CITY)) {
			st.add("city" + SPAWN_CITY);
			CityBuilder.build(ow, SPAWN_CITY);
		}
		int x = Cities.CITY[SPAWN_CITY][0], z = Cities.CITY[SPAWN_CITY][1] + 60;
		ow.getChunk(x >> 4, z >> 4);
		int y = ow.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z);
		ow.setSpawnPos(new BlockPos(x, y, z), 0.0f);
	}

	private static void tick(MinecraftServer server) {
		if (server.getTicks() % 60 != 0) return;
		ServerWorld ow = server.getOverworld();
		if (!ContinentGenerator.isContinent(ow)) return;
		WorldState st = WorldState.get(server);
		for (ServerPlayerEntity p : ow.getPlayers()) {
			for (int i = 0; i < Cities.COUNT; i++) {
				if (!st.has("city" + i) && d2(p, Cities.CITY[i]) < 160 * 160) {
					st.add("city" + i);
					p.sendMessage(Text.literal("Впереди — " + Cities.NAME[i]).formatted(Formatting.GOLD), true);
					try { CityBuilder.build(ow, i); } catch (Throwable t) { t.printStackTrace(); }
				}
				if (!st.has("gate" + i) && d2(p, Cities.GATE[i]) < 140 * 140) {
					st.add("gate" + i);
					try { GateBuilder.build(ow, i); } catch (Throwable t) { t.printStackTrace(); }
				}
			}
		}
	}

	private static double d2(ServerPlayerEntity p, int[] c) {
		double dx = p.getX() - c[0], dz = p.getZ() - c[1];
		return dx * dx + dz * dz;
	}
}
