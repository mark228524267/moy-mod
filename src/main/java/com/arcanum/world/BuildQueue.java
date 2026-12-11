package com.arcanum.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Очередь построек: города и входы в подземелья строятся по одному-два чанка за тик, а не целиком за один тик.
 * Раньше постройка шла синхронно (десятки тысяч блоков + принудительная загрузка чанков прямо в тике сервера),
 * из-за чего сервер зависал, срабатывал «watchdog» и мир вылетал. Теперь чанк строится, только когда он уже загружен;
 * готовность каждого чанка записывается в WorldState, поэтому после вылета или выхода из мира стройка продолжается с того же места.
 */
public final class BuildQueue {
	private static final class Job {
		final boolean city;
		final int idx;
		final List<int[]> chunks = new ArrayList<>();
		final Set<Long> forced = new HashSet<>();
		int next = 0;

		Job(boolean city, int idx) { this.city = city; this.idx = idx; }

		String doneFlag() { return (city ? "city" : "gate") + idx; }

		String chunkFlag(int[] c) { return "b" + (city ? "c" : "g") + idx + ":" + c[0] + "," + c[1]; }
	}

	private static final List<Job> JOBS = new ArrayList<>();

	private BuildQueue() {}

	public static void reset() { JOBS.clear(); }

	public static boolean pending(boolean city, int idx) {
		for (Job j : JOBS) if (j.city == city && j.idx == idx) return true;
		return false;
	}

	public static void enqueue(boolean city, int idx) {
		if (pending(city, idx)) return;
		Job j = new Job(city, idx);
		int cx = (city ? Cities.CITY : Cities.GATE)[idx][0], cz = (city ? Cities.CITY : Cities.GATE)[idx][1];
		int r = city ? Cities.WALL[idx] + 8 : GateBuilder.R + 2;
		for (int x = (cx - r) >> 4; x <= (cx + r) >> 4; x++) {
			for (int z = (cz - r) >> 4; z <= (cz + r) >> 4; z++) j.chunks.add(new int[]{x, z});
		}
		final int mx = cx >> 4, mz = cz >> 4;
		j.chunks.sort((a, b) -> Integer.compare((a[0] - mx) * (a[0] - mx) + (a[1] - mz) * (a[1] - mz), (b[0] - mx) * (b[0] - mx) + (b[1] - mz) * (b[1] - mz)));
		JOBS.add(j);
	}

	public static void tick(MinecraftServer server) {
		if (JOBS.isEmpty()) return;
		ServerWorld ow = server.getOverworld();
		WorldState st = WorldState.get(server);
		Job j = JOBS.get(0);
		while (j.next < j.chunks.size() && st.has(j.chunkFlag(j.chunks.get(j.next)))) j.next++;
		// просим загрузить несколько ближайших чанков вперёд (загрузка идёт в фоне, тик не блокируется)
		for (int k = j.next; k < Math.min(j.chunks.size(), j.next + 6); k++) {
			int[] c = j.chunks.get(k);
			if (j.forced.add(ChunkPos.toLong(c[0], c[1]))) ow.setChunkForced(c[0], c[1], true);
		}
		int budget = j.city ? 2 : 1;
		while (budget > 0 && j.next < j.chunks.size()) {
			int[] c = j.chunks.get(j.next);
			String flag = j.chunkFlag(c);
			if (st.has(flag)) { j.next++; continue; }
			WorldChunk ch = ow.getChunkManager().getWorldChunk(c[0], c[1]);
			if (ch == null) break;     // ещё не загрузился — подождём следующего тика
			try {
				if (j.city) CityBuilder.build(ow, j.idx, c[0], c[1]);
				else GateBuilder.build(ow, j.idx, c[0], c[1]);
			} catch (Throwable t) {
				t.printStackTrace();
			}
			ch.setNeedsSaving(true);
			st.add(flag);
			if (j.forced.remove(ChunkPos.toLong(c[0], c[1]))) ow.setChunkForced(c[0], c[1], false);
			j.next++;
			budget--;
		}
		if (j.next >= j.chunks.size()) {
			for (long l : new ArrayList<>(j.forced)) {
				ChunkPos cp = new ChunkPos(l);
				ow.setChunkForced(cp.x, cp.z, false);
			}
			st.add(j.doneFlag());
			JOBS.remove(0);
		}
	}
}
