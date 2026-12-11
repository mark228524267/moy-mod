package com.arcanum.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/** Дороги между городами (каждый город соединён с двумя ближайшими) и от города к входу в подземелье. */
public final class Roads {
	public static final List<double[][]> LINES = new ArrayList<>();

	static {
		boolean[][] done = new boolean[Cities.COUNT][Cities.COUNT];
		for (int i = 0; i < Cities.COUNT; i++) {
			Integer[] order = new Integer[Cities.COUNT];
			for (int k = 0; k < order.length; k++) order[k] = k;
			final int fi = i;
			java.util.Arrays.sort(order, (a, b) -> Double.compare(dist(Cities.CITY[fi], Cities.CITY[a]), dist(Cities.CITY[fi], Cities.CITY[b])));
			int linked = 0;
			for (int k = 0; k < order.length && linked < 2; k++) {
				int j = order[k];
				if (j == i || Cities.CONT[j] != Cities.CONT[i]) continue;
				linked++;
				if (done[i][j] || done[j][i]) continue;
				done[i][j] = true;
				LINES.add(line(Cities.CITY[i], Cities.CITY[j], Cities.WALL[i] + 3, Cities.WALL[j] + 3, i * 10 + j));
			}
			LINES.add(line(Cities.CITY[i], Cities.GATE[i], Cities.WALL[i] + 3, 3, 100 + i));
		}
	}

	private static double dist(int[] a, int[] b) { return Math.hypot(a[0] - b[0], a[1] - b[1]); }

	/** Ломаная с плавными изгибами от точки a (отступ trimA) до точки b (отступ trimB). */
	private static double[][] line(int[] a, int[] b, double trimA, double trimB, int salt) {
		double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
		double ux = dx / len, uz = dz / len, px = -uz, pz = ux;
		double s0 = trimA, s1 = len - trimB;
		int n = Math.max(2, (int) ((s1 - s0) / 12));
		double[][] pts = new double[n + 1][2];
		for (int k = 0; k <= n; k++) {
			double t = k / (double) n, s = s0 + (s1 - s0) * t;
			double off = Math.sin(t * Math.PI * 2.5 + salt) * 18.0 * Math.sin(t * Math.PI);
			pts[k][0] = a[0] + ux * s + px * off;
			pts[k][1] = a[1] + uz * s + pz * off;
		}
		return pts;
	}

	private static double segDist(double x, double z, double[] a, double[] b) {
		double vx = b[0] - a[0], vz = b[1] - a[1], l2 = vx * vx + vz * vz;
		double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * vx + (z - a[1]) * vz) / l2));
		return Math.hypot(x - (a[0] + vx * t), z - (a[1] + vz * t));
	}

	public static void apply(ServerWorld w, WorldChunk chunk) {
		if (!ContinentGenerator.isContinent(w)) return;
		int minX = chunk.getPos().getStartX(), minZ = chunk.getPos().getStartZ();
		List<double[][]> near = new ArrayList<>();
		for (double[][] pl : LINES) {
			for (int k = 0; k + 1 < pl.length; k++) {
				double lx = Math.min(pl[k][0], pl[k + 1][0]) - 4, hx = Math.max(pl[k][0], pl[k + 1][0]) + 4;
				double lz = Math.min(pl[k][1], pl[k + 1][1]) - 4, hz = Math.max(pl[k][1], pl[k + 1][1]) + 4;
				if (hx >= minX && lx <= minX + 15 && hz >= minZ && lz <= minZ + 15) near.add(new double[][]{pl[k], pl[k + 1]});
			}
		}
		if (near.isEmpty()) return;
		boolean changed = false;
		BlockPos.Mutable m = new BlockPos.Mutable();
		for (int x = minX; x < minX + 16; x++) {
			for (int z = minZ; z < minZ + 16; z++) {
				double best = 99;
				for (double[][] s : near) best = Math.min(best, segDist(x + 0.5, z + 0.5, s[0], s[1]));
				if (best > 1.7) continue;
				int y = ContinentTerrain.height(x, z);
				if (y > 110) continue;
				if (y < ContinentTerrain.SEA + 1) {
					// мост через воду: настил на уровне моря + перила
					if (ContinentTerrain.shape(x, z) < -0.3) continue;
					int by = ContinentTerrain.SEA + 1;
					for (int dy = 1; dy <= 4; dy++) chunk.setBlockState(m.set(x, by + dy, z), Blocks.AIR.getDefaultState(), false);
					chunk.setBlockState(m.set(x, by, z), (((x + z) & 3) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS).getDefaultState(), false);
					if (best > 1.0) chunk.setBlockState(m.set(x, by + 1, z), Blocks.OAK_FENCE.getDefaultState(), false);
					if (((x ^ z) & 7) == 0) for (int dy = 1; dy < 6 && by - dy > y; dy++) chunk.setBlockState(m.set(x, by - dy, z), Blocks.OAK_LOG.getDefaultState(), false);
					changed = true;
					continue;
				}
				BlockState top = chunk.getBlockState(m.set(x, y, z));
				if (!(top.isOf(Blocks.GRASS_BLOCK) || top.isOf(Blocks.DIRT) || top.isOf(Blocks.SAND) || top.isOf(Blocks.COARSE_DIRT) || top.isOf(Blocks.DIRT_PATH))) continue;
				for (int dy = 1; dy <= 4; dy++) {
					BlockState above = chunk.getBlockState(m.set(x, y + dy, z));
					if (!above.isAir() && above.getFluidState().isEmpty()) chunk.setBlockState(m.set(x, y + dy, z), Blocks.AIR.getDefaultState(), false);
				}
				int r = (x * 31 + z * 17) & 7;
				BlockState road = (r < 5 ? Blocks.DIRT_PATH : r < 7 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).getDefaultState();
				chunk.setBlockState(m.set(x, y, z), road, false);
				changed = true;
			}
		}
		if (changed) chunk.setNeedsSaving(true);
	}
}
