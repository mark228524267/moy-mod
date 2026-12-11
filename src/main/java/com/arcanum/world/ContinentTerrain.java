package com.arcanum.world;

/**
 * Форма материка и рельеф. Чистая математика без зависимостей от Minecraft:
 * тот же алгоритм повторён в tools/gen_world.py (карта и координаты городов считаются им).
 */
public final class ContinentTerrain {
	public static final int SEA = 63;
	/** Три материка: центр x, центр z, радиус. 0 — главный, 1 — западный, 2 — восточный. */
	public static final double[][] CONT = {{0, 0, 5600}, {-12000, -1800, 4300}, {11800, 3200, 4100}};
	/** Карта охватывает квадрат [-MAP_HALF, MAP_HALF] по x и z. */
	public static final int MAP_HALF = 18000;

	public static final int OCEAN_DEEP = 0, OCEAN = 1, BEACH = 2, PLAINS = 3, FOREST = 4, TAIGA = 5, DESERT = 6, SWAMP = 7, MOUNTAINS = 8;

	private ContinentTerrain() {}

	private static int hash(int x, int z, int seed) {
		int h = x * 374761393 + z * 668265263 + seed * 1442695041;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= (h >>> 16);
		return h;
	}

	private static double rnd(int x, int z, int seed) {
		return ((hash(x, z, seed) & 0xFFFFFF) / (double) 0x1000000) * 2.0 - 1.0;
	}

	private static double smooth(double t) { return t * t * (3.0 - 2.0 * t); }

	private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

	private static double vnoise(double x, double z, int seed) {
		int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
		double fx = smooth(x - xi), fz = smooth(z - zi);
		double a = rnd(xi, zi, seed), b = rnd(xi + 1, zi, seed), c = rnd(xi, zi + 1, seed), d = rnd(xi + 1, zi + 1, seed);
		return lerp(lerp(a, b, fx), lerp(c, d, fx), fz);
	}

	private static double fbm(double x, double z, int seed, int oct) {
		double sum = 0, amp = 1, norm = 0, f = 1;
		for (int i = 0; i < oct; i++) {
			sum += amp * vnoise(x * f, z * f, seed + i * 131);
			norm += amp;
			amp *= 0.5;
			f *= 2.0;
		}
		return sum / norm;
	}

	/** > 0 — суша, <= 0 — море. Берётся лучший из трёх материков. */
	public static double shape(double x, double z) {
		double best = -0.9;
		for (int i = 0; i < CONT.length; i++) {
			double ox = x - CONT[i][0], oz = z - CONT[i][1];
			if (Math.sqrt(ox * ox + oz * oz) / CONT[i][2] > 2.2) continue;
			double wx = ox + 380.0 * fbm(x / 900.0, z / 900.0, 11 + i * 7, 3);
			double wz = oz + 380.0 * fbm(x / 900.0 + 50.5, z / 900.0 + 50.5, 12 + i * 7, 3);
			double d = Math.sqrt(wx * wx + wz * wz) / CONT[i][2];
			double lobes = 0.30 * fbm(x / 1400.0, z / 1400.0, 13 + i * 7, 3);
			best = Math.max(best, 1.0 - d + lobes);
		}
		return best;
	}

	/** Номер материка, которому принадлежит точка (ближайший по форме). */
	public static int continentOf(double x, double z) {
		int bi = 0; double bs = -9;
		for (int i = 0; i < CONT.length; i++) {
			double ox = x - CONT[i][0], oz = z - CONT[i][1];
			double s = 1.0 - Math.sqrt(ox * ox + oz * oz) / CONT[i][2];
			if (s > bs) { bs = s; bi = i; }
		}
		return bi;
	}

	public static int height(int x, int z) {
		double s = shape(x, z);
		if (s <= 0) {
			double depth = Math.min(1.0, -s * 3.0);
			return (int) Math.floor(SEA - 2 - depth * 38.0);
		}
		double coast = Math.min(1.0, s * 6.0);
		double hills = 0.5 + 0.5 * fbm(x / 260.0, z / 260.0, 21, 4);
		double mount = Math.max(0.0, fbm(x / 700.0 + 7.0, z / 700.0 + 7.0, 22, 3));
		double h = SEA + 1 + coast * (3.0 + hills * 14.0) + mount * mount * coast * 55.0 * Math.min(1.0, s * 1.5);
		return (int) Math.floor(h);
	}

	public static int biome(int x, int z) {
		double s = shape(x, z);
		if (s <= -0.15) return OCEAN_DEEP;
		if (s <= 0) return OCEAN;
		if (s < 0.02) return BEACH;
		int h = height(x, z);
		if (h > 105) return MOUNTAINS;
		double t = fbm(x / 1100.0, z / 1100.0, 31, 2), m = fbm(x / 900.0, z / 900.0, 32, 2);
		if (t > 0.30 && m < 0.10) return DESERT;
		if (t < -0.30) return TAIGA;
		if (m > 0.35 && t > -0.10) return SWAMP;
		if (m > 0.10) return FOREST;
		return PLAINS;
	}

	/** Годится ли точка для города: ровная суша без гор и воды. */
	public static boolean buildable(int x, int z) {
		if (shape(x, z) < 0.18) return false;
		int h = height(x, z);
		if (h < SEA + 3 || h > 95) return false;
		int b = biome(x, z);
		return b != MOUNTAINS && b != SWAMP;
	}
}
