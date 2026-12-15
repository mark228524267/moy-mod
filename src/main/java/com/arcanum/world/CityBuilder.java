package com.arcanum.world;

import com.arcanum.ModEntities;
import com.arcanum.mob.CitizenEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Строит средневековый город по чанкам (за один вызов — один чанк, см. BuildQueue).
 * Город — сетка кварталов (по 4 дома в квартале), стена с башнями и 4 воротами, площадь с колодцем.
 * Столица материка в несколько раз больше обычного города, в ней замок и король; в остальных городах короля нет.
 * Вся случайность зависит только от координат, поэтому части города в соседних чанках стыкуются.
 */
public final class CityBuilder {
	private static final int FL = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
	private static final int P = 24;              // шаг сетки улиц
	private static final int PLAZA = 15;          // радиус площади
	private static final String[] NAMES = {"Ратибор", "Добрыня", "Борислав", "Гродо", "Милан", "Светозар", "Вальтер", "Эдгар", "Гавриил", "Тихон",
			"Ярополк", "Лукьян", "Арно", "Бертран", "Орсон", "Фома", "Радим", "Гэвин"};
	private static final String[] JOBS = {"Горожанин", "Горожанка", "Пекарь", "Ткач", "Бондарь", "Плотник", "Охотник", "Крестьянин", "Подмастерье", "Старик", "Прачка", "Рыбак", "Гончар", "Писарь"};
	private static final Block[] WALL = {Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS, Blocks.STONE_BRICKS, Blocks.BRICKS, Blocks.ACACIA_PLANKS, Blocks.MUD_BRICKS, Blocks.WHITE_TERRACOTTA};
	private static final Block[] FRAME = {Blocks.STRIPPED_OAK_LOG, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LOG, Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_ACACIA_LOG, Blocks.STRIPPED_OAK_LOG, Blocks.DARK_OAK_LOG};
	private static final Block[] ROOF = {Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.BRICK_STAIRS, Blocks.COBBLESTONE_STAIRS, Blocks.STONE_BRICK_STAIRS, Blocks.ACACIA_STAIRS, Blocks.MUD_BRICK_STAIRS, Blocks.DEEPSLATE_TILE_STAIRS};
	private static final Block[] DOOR = {Blocks.OAK_DOOR, Blocks.SPRUCE_DOOR, Blocks.BIRCH_DOOR, Blocks.DARK_OAK_DOOR, Blocks.OAK_DOOR, Blocks.ACACIA_DOOR, Blocks.JUNGLE_DOOR, Blocks.DARK_OAK_DOOR};
	private static final Block[] BASE = {Blocks.COBBLESTONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS};
	private static final Block[] FLOOR = {Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS};
	private static final Block[] BEDS = {Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GREEN_BED, Blocks.YELLOW_BED, Blocks.WHITE_BED, Blocks.ORANGE_BED, Blocks.PURPLE_BED, Blocks.CYAN_BED};
	private static final Block[] CARPETS = {Blocks.RED_CARPET, Blocks.BROWN_CARPET, Blocks.GREEN_CARPET, Blocks.BLUE_CARPET, Blocks.GRAY_CARPET, Blocks.ORANGE_CARPET};
	private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.RED_TULIP, Blocks.ALLIUM};
	private static final Block[] GLASS = {Blocks.RED_STAINED_GLASS_PANE, Blocks.BLUE_STAINED_GLASS_PANE, Blocks.YELLOW_STAINED_GLASS_PANE, Blocks.GREEN_STAINED_GLASS_PANE, Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.ORANGE_STAINED_GLASS_PANE};
	/** Высота этажа дома (пол до пола). */
	private static final int FH = 4;
	/** Церковь: прямоугольник относительно центра города. Башня z 4..8, нава z 8..21, x 31..41. */
	private static final int CH_X1 = 31, CH_X2 = 41, CH_Z1 = 4, CH_Z2 = 21;
	private static final String[] KINGS = {"Аларик", "Годфрид", "Владимир", "Эдмунд", "Ростислав", "Фридрих", "Эльдар"};

	private final ServerWorld w;
	private final int idx, cx, cz, y0, wall, ccx, ccz;
	private final boolean capital;
	/** Границы текущего чанка относительно центра города. */
	private final int lx0, lx1, lz0, lz1;
	/** Прямоугольник замка (только в столице), относительно центра. */
	private final int kx1 = -22, kx2 = 22, kz1 = -78, kz2 = -42;

	private CityBuilder(ServerWorld w, int idx, int ccx, int ccz) {
		this.w = w;
		this.idx = idx;
		this.ccx = ccx;
		this.ccz = ccz;
		this.cx = Cities.CITY[idx][0];
		this.cz = Cities.CITY[idx][1];
		this.wall = Cities.WALL[idx];
		this.capital = Cities.CAPITAL[idx];
		this.y0 = baseHeight(idx);
		this.lx0 = ccx * 16 - cx;
		this.lx1 = lx0 + 15;
		this.lz0 = ccz * 16 - cz;
		this.lz1 = lz0 + 15;
	}

	/** Высота основания города (одинаковая для всех чанков). */
	public static int baseHeight(int idx) {
		int cx = Cities.CITY[idx][0], cz = Cities.CITY[idx][1], step = (int) (Cities.WALL[idx] * 0.5), sum = 0;
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) sum += ContinentTerrain.height(cx + dx * step, cz + dz * step);
		return Math.max(ContinentTerrain.SEA + 2, Math.round(sum / 9f));
	}

	/** Строит часть города, лежащую в чанке (ccx, ccz). Чанк должен быть загружен. */
	public static void build(ServerWorld w, int idx, int ccx, int ccz) {
		new CityBuilder(w, idx, ccx, ccz).run();
	}

	// ---------- примитивы ----------
	private boolean in(int dx, int dz) { return dx >= lx0 && dx <= lx1 && dz >= lz0 && dz <= lz1; }

	private void set(int dx, int y, int dz, BlockState s) {
		if (in(dx, dz)) w.setBlockState(new BlockPos(cx + dx, y, cz + dz), s, FL);
	}

	private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		int ax = Math.max(Math.min(x1, x2), lx0), bx = Math.min(Math.max(x1, x2), lx1);
		int az = Math.max(Math.min(z1, z2), lz0), bz = Math.min(Math.max(z1, z2), lz1);
		for (int x = ax; x <= bx; x++)
			for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
				for (int z = az; z <= bz; z++) set(x, y, z, s);
	}

	private static BlockState st(Block b) { return b.getDefaultState(); }

	private static BlockState stairs(Block b, Direction f) { return b.getDefaultState().with(StairsBlock.FACING, f); }

	private static int hash(int x, int z, int seed) {
		int h = x * 374761393 + z * 668265263 + seed * 1442695041;
		h = (h ^ (h >>> 13)) * 1274126177;
		return (h ^ (h >>> 16)) & 0x7FFFFFFF;
	}

	private BlockState cobble(int dx, int dz) {
		int r = hash(dx, dz, 5) % 10;
		return st(r < 5 ? Blocks.COBBLESTONE : r < 8 ? Blocks.GRAVEL : Blocks.ANDESITE);
	}

	/** Расстояние от оси ближайшей улицы по одной координате. */
	private static int streetOff(int v) {
		int m = Math.floorMod(v, P);
		return Math.min(m, P - m);
	}

	private void run() {
		int R = wall + 8;
		// 1. расчистка и основание
		for (int dx = Math.max(-R, lx0); dx <= Math.min(R, lx1); dx++) {
			for (int dz = Math.max(-R, lz0); dz <= Math.min(R, lz1); dz++) {
				if (dx * dx + dz * dz > R * R) continue;
				int x = cx + dx, z = cz + dz;
				int h = ContinentTerrain.height(x, z);
				int top = Math.max(h, y0) + 14;
				for (int y = y0 + 1; y <= top; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.AIR.getDefaultState(), FL);
				}
				for (int y = h; y < y0; y++) w.setBlockState(new BlockPos(x, y, z), st(Blocks.DIRT), FL);
				w.setBlockState(new BlockPos(x, y0, z), st(Blocks.GRASS_BLOCK), FL);
			}
		}
		// 2. улицы и площадь
		for (int dx = Math.max(-wall, lx0); dx <= Math.min(wall, lx1); dx++) {
			for (int dz = Math.max(-wall, lz0); dz <= Math.min(wall, lz1); dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > (wall - 1) * (wall - 1)) continue;
				if (d2 <= PLAZA * PLAZA) { set(dx, y0, dz, st(((dx + dz) & 1) == 0 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE)); continue; }
				boolean main = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
				boolean side = streetOff(dx) <= 1 || streetOff(dz) <= 1;
				if (main || side) set(dx, y0, dz, cobble(dx, dz));
			}
		}
		walls();
		well();
		// фонари вдоль главных улиц
		for (int t = 10; t < wall - 4; t += 8) {
			for (int s : new int[]{-1, 1}) { lamp(t, 3 * s); lamp(-t, 3 * s); lamp(3 * s, t); lamp(3 * s, -t); }
		}
		if (capital) castle();
		church();
		houses();
		streetLamps();
		spawnNpcs();
	}

	private void walls() {
		int W = wall;
		for (int dx = Math.max(-W - 3, lx0); dx <= Math.min(W + 3, lx1); dx++) {
			for (int dz = Math.max(-W - 3, lz0); dz <= Math.min(W + 3, lz1); dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 < W * W || d2 > (W + 3) * (W + 3)) continue;
				boolean gate = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
				for (int y = 1; y <= 9; y++) {
					if (gate && y <= 5) continue;
					set(dx, y0 + y, dz, st(y == 9 && ((dx + dz) & 1) == 0 ? Blocks.AIR : Blocks.STONE_BRICKS));
				}
				if (gate) set(dx, y0, dz, cobble(dx, dz));
			}
		}
		// башни у ворот
		for (int[] g : new int[][]{{W + 1, 0}, {-W - 1, 0}, {0, W + 1}, {0, -W - 1}}) {
			for (int s : new int[]{-6, 6}) {
				int tx = g[0] == 0 ? s : g[0], tz = g[1] == 0 ? s : g[1];
				tower(tx, tz, 14);
			}
		}
		// башни по всей стене
		int n = Math.max(8, W / 6);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n + 0.1;
			int tx = (int) Math.round(Math.cos(a) * (W + 1)), tz = (int) Math.round(Math.sin(a) * (W + 1));
			if (Math.abs(tx) <= 9 || Math.abs(tz) <= 9) continue;
			tower(tx, tz, 12);
		}
	}

	private void tower(int tx, int tz, int h) {
		fill(tx - 2, y0 + 1, tz - 2, tx + 2, y0 + h, tz + 2, st(Blocks.STONE_BRICKS));
		fill(tx - 1, y0 + h + 1, tz - 1, tx + 1, y0 + h + 1, tz + 1, st(Blocks.STONE_BRICK_SLAB));
		for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
			if ((Math.abs(a) == 2 || Math.abs(b) == 2) && ((a + b) & 1) == 0) set(tx + a, y0 + h + 1, tz + b, st(Blocks.STONE_BRICKS));
		}
		set(tx, y0 + 6, tz + (tz > 0 ? -3 : 3), st(Blocks.LANTERN));
	}

	private void well() {
		fill(-1, y0, -1, 1, y0, 1, st(Blocks.COBBLESTONE));
		set(0, y0, 0, st(Blocks.WATER));
		for (int[] p : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) fill(p[0], y0 + 1, p[1], p[0], y0 + 3, p[1], st(Blocks.OAK_FENCE));
		fill(-1, y0 + 4, -1, 1, y0 + 4, 1, st(Blocks.SPRUCE_SLAB));
	}

	private void lamp(int dx, int dz) {
		fill(dx, y0 + 1, dz, dx, y0 + 3, dz, st(Blocks.OAK_FENCE));
		set(dx, y0 + 4, dz, st(Blocks.LANTERN));
	}

	private static Block pick(Block[] a, int h) { return a[Math.floorMod(h, a.length)]; }

	private void door(int x, int z, Direction facing, Block doorBlock) {
		set(x, y0 + 1, z, doorBlock.getDefaultState().with(DoorBlock.FACING, facing).with(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, y0 + 2, z, doorBlock.getDefaultState().with(DoorBlock.FACING, facing).with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** Кровать: изголовье в направлении facing от ножной части. */
	private void bed(int x, int y, int z, Direction facing, Block bedBlock) {
		set(x, y, z, bedBlock.getDefaultState().with(BedBlock.FACING, facing).with(BedBlock.PART, BedPart.FOOT));
		set(x + facing.getOffsetX(), y, z + facing.getOffsetZ(), bedBlock.getDefaultState().with(BedBlock.FACING, facing).with(BedBlock.PART, BedPart.HEAD));
	}

	/** Стойка-фонарь: забор и фонарь сверху (устойчивее подвешенного в воздухе). */
	private void post(int x, int y, int z, int h) {
		fill(x, y, z, x, y + h - 1, z, st(Blocks.OAK_FENCE));
		set(x, y + h, z, st(Blocks.LANTERN));
	}

	/** Двускатная крыша; alongX — конёк вдоль X. Возвращает высоту конька. */
	private int gable(int x1, int z1, int x2, int z2, int yb, boolean alongX, Block stair, BlockState fill) {
		int k = 0, top = yb;
		if (alongX) {
			while (z1 - 1 + k <= z2 + 1 - k) {
				int zn = z1 - 1 + k, zs = z2 + 1 - k, y = yb + k;
				top = y;
				for (int x = x1 - 1; x <= x2 + 1; x++) {
					if (zn == zs) set(x, y, zn, fill);
					else { set(x, y, zn, stairs(stair, Direction.SOUTH)); set(x, y, zs, stairs(stair, Direction.NORTH)); }
				}
				for (int z = zn + 1; z <= zs - 1; z++) { set(x1, y, z, fill); set(x2, y, z, fill); }
				k++;
			}
		} else {
			while (x1 - 1 + k <= x2 + 1 - k) {
				int xw = x1 - 1 + k, xe = x2 + 1 - k, y = yb + k;
				top = y;
				for (int z = z1 - 1; z <= z2 + 1; z++) {
					if (xw == xe) set(xw, y, z, fill);
					else { set(xw, y, z, stairs(stair, Direction.EAST)); set(xe, y, z, stairs(stair, Direction.WEST)); }
				}
				for (int x = xw + 1; x <= xe - 1; x++) { set(x, y, z1, fill); set(x, y, z2, fill); }
				k++;
			}
		}
		return top;
	}

	/** Шатровая (пирамидальная) крыша. Возвращает высоту вершины. */
	private int hip(int x1, int z1, int x2, int z2, int yb, Block stair, BlockState fill) {
		int k = 0, top = yb;
		while (x1 - 1 + k <= x2 + 1 - k && z1 - 1 + k <= z2 + 1 - k) {
			int xa = x1 - 1 + k, xb = x2 + 1 - k, za = z1 - 1 + k, zb = z2 + 1 - k, y = yb + k;
			top = y;
			if (xa == xb || za == zb) {
				for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) set(x, y, z, fill);
			} else {
				for (int x = xa; x <= xb; x++) { set(x, y, za, stairs(stair, Direction.SOUTH)); set(x, y, zb, stairs(stair, Direction.NORTH)); }
				for (int z = za + 1; z <= zb - 1; z++) { set(xa, y, z, stairs(stair, Direction.EAST)); set(xb, y, z, stairs(stair, Direction.WEST)); }
			}
			k++;
		}
		return top;
	}

	/** Дома: в каждом квартале сетки — 4 участка, у каждого дома свой размер, этажность, крыша и материалы. */
	private void houses() {
		int kmax = wall / P + 1;
		List<int[]> lots = lots(kmax);
		for (int i = 0; i < lots.size(); i++) {
			int[] l = lots.get(i);
			int kind = i == 0 || (capital && i == 2) ? 1 : i == 1 || (capital && i == 3) ? 2 : 0;
			house(l[0], l[1], l[2], kind);
		}
	}

	/** Все участки города по порядку удаления от центра: {центр x, центр z, сторона двери}. */
	private List<int[]> lots(int kmax) {
		List<int[]> out = new ArrayList<>();
		for (int k = -kmax; k <= kmax; k++) {
			for (int m = -kmax; m <= kmax; m++) {
				int bx = k * P + P / 2, bz = m * P + P / 2;
				for (int sx : new int[]{-5, 5}) {
					for (int sz : new int[]{-5, 5}) {
						int lx = bx + sx, lz = bz + sz;
						double dist = Math.sqrt((double) lx * lx + (double) lz * lz);
						if (dist < PLAZA + 8 || dist > wall - 10) continue;
						if (capital && lx > kx1 - 12 && lx < kx2 + 12 && lz > kz1 - 12 && lz < kz2 + 14) continue;
						if (lx >= CH_X1 - 5 && lx <= CH_X2 + 5 && lz >= CH_Z1 - 2 && lz <= CH_Z2 + 3) continue; // место церкви
						out.add(new int[]{lx, lz, sz < 0 ? -1 : 1});
					}
				}
			}
		}
		out.sort((a, b) -> Double.compare((double) a[0] * a[0] + (double) a[1] * a[1], (double) b[0] * b[0] + (double) b[1] * b[1]));
		return out;
	}

	/** kind: 0 — жилой дом, 1 — кузница, 2 — лавка торговца. doorSide: -1 дверь на север, +1 на юг. */
	private void house(int lx, int lz, int doorSide, int kind) {
		int h = hash(lx, lz, 21);
		int pal = kind == 1 ? 3 : h % 8;
		int wd = kind == 0 ? 6 + (h >> 4) % 4 : 9;      // 6..9
		int dp = kind == 0 ? 7 + (h >> 8) % 3 : 8;      // 7..9
		int floors = kind == 0 ? 1 + (h >> 12) % 3 : 1;  // 1..3
		if (kind == 0 && wd <= 7 && dp >= 9 && floors == 1 && (h >> 3) % 2 == 0) floors = 2;
		int rt = kind == 0 ? (h >> 16) % 8 : (kind == 1 ? 0 : 3); // 0-2 коньком по X, 3-4 по Z, 5-6 шатёр, 7 плоская
		if (rt == 7 && floors == 1) rt = 1;
		int x1 = lx - wd / 2, x2 = x1 + wd - 1, z1 = lz - dp / 2, z2 = z1 + dp - 1;
		if (x2 < lx0 - 3 || x1 > lx1 + 3 || z2 < lz0 - 3 || z1 > lz1 + 3) return;
		BlockState wallB = st(WALL[pal]), frame = st(FRAME[pal]), base = st(BASE[pal]), floorB = st(FLOOR[pal]);
		Block roofB = ROOF[pal];
		int tH = floors * FH;
		boolean north = doorSide < 0;
		int doorZ = north ? z1 : z2, outZ = north ? -1 : 1;
		int doorX = x1 + 2 + Math.floorMod(h >> 20, Math.max(1, wd - 4));
		Direction in = north ? Direction.SOUTH : Direction.NORTH;

		// пол первого этажа и стены
		fill(x1, y0, z1, x2, y0, z2, floorB);
		for (int y = 1; y <= tH; y++) {
			boolean band = y % FH == 0; // пояс на уровне перекрытия
			for (int x = x1; x <= x2; x++) {
				for (int z = z1; z <= z2; z++) {
					boolean edgeX = x == x1 || x == x2, edgeZ = z == z1 || z == z2;
					if (!edgeX && !edgeZ) continue;
					BlockState b = wallB;
					if (edgeX && edgeZ) b = frame;
					else if (y == 1) b = base;
					else if (band) b = frame;
					set(x, y0 + y, z, b);
				}
			}
		}
		// интерьер: расчистка (уровень выше земли чист, но на случай деревьев/травы)
		for (int k = 0; k < floors; k++) fill(x1 + 1, y0 + k * FH + 1, z1 + 1, x2 - 1, y0 + k * FH + 3, z2 - 1, st(Blocks.AIR));
		// перекрытия и лестницы
		int sx = x1 + 1;
		int s0 = north ? z1 + 1 : z2 - 5;   // лестница идёт на юг (от s0 к s0+4)
		for (int k = 1; k < floors; k++) {
			int yf = y0 + k * FH;
			fill(x1 + 1, yf, z1 + 1, x2 - 1, yf, z2 - 1, floorB);
			fill(sx, yf, s0 + 1, sx, yf, s0 + 3, st(Blocks.AIR)); // проём
		}
		for (int k = 0; k < floors - 1; k++) {
			int yf = y0 + k * FH;
			for (int i = 0; i < 4; i++) set(sx, yf + 1 + i, s0 + i, stairs(Blocks.OAK_STAIRS, Direction.SOUTH));
			// перила вдоль лестницы
			for (int i = 1; i <= 3; i++) set(sx + 1, yf + 1 + i, s0 + i, st(Blocks.AIR));
		}
		// дверь, лампа у двери, дорожка к улице
		door(doorX, doorZ, in, DOOR[pal]);
		set(doorX, y0 + 3, doorZ, st(Blocks.OAK_PLANKS));
		int lampX = doorX + 1 <= x2 - 1 ? doorX + 1 : doorX - 1;
		post(lampX, y0 + 1, doorZ + outZ, 2);
		for (int t = 1; t <= 7; t++) {
			int pz = doorZ + outZ * t;
			if (streetOff(pz) <= 1) break;
			set(doorX, y0, pz, cobble(doorX, pz));
		}
		// окна на каждом этаже
		boolean tall = (h >> 6) % 2 == 0;
		for (int k = 0; k < floors; k++) {
			int yw = y0 + k * FH + 2;
			for (int x = x1 + 2; x <= x2 - 2; x += 2) {
				for (int zz : new int[]{z1, z2}) {
					if (k == 0 && zz == doorZ && Math.abs(x - doorX) <= 1) continue;
					set(x, yw, zz, st(Blocks.GLASS_PANE));
					if (tall) set(x, yw + 1, zz, st(Blocks.GLASS_PANE));
				}
			}
			for (int z = z1 + 2; z <= z2 - 2; z += 2) {
				set(x1, yw, z, st(Blocks.GLASS_PANE)); set(x2, yw, z, st(Blocks.GLASS_PANE));
				if (tall) { set(x1, yw + 1, z, st(Blocks.GLASS_PANE)); set(x2, yw + 1, z, st(Blocks.GLASS_PANE)); }
			}
		}
		// балкон на втором этаже
		if (floors >= 2 && kind == 0 && (h >> 9) % 2 == 0) {
			int yb2 = y0 + FH;
			for (int y = 1; y <= 2; y++) set(doorX, yb2 + y, doorZ, st(Blocks.AIR));
			for (int t = 1; t <= 2; t++) for (int dx = -1; dx <= 1; dx++) set(doorX + dx, yb2, doorZ + outZ * t, st(Blocks.SPRUCE_PLANKS));
			for (int dx = -1; dx <= 1; dx++) set(doorX + dx, yb2 + 1, doorZ + outZ * 2, st(Blocks.OAK_FENCE));
			for (int t = 1; t <= 2; t++) { set(doorX - 1, yb2 + 1, doorZ + outZ * t, st(Blocks.OAK_FENCE)); set(doorX + 1, yb2 + 1, doorZ + outZ * t, st(Blocks.OAK_FENCE)); }
			set(doorX - 1, yb2 + 2, doorZ + outZ * 2, st(Blocks.LANTERN));
		}
		// крыша
		int ridge;
		BlockState fillB = wallB;
		if (rt == 7) {
			fill(x1 - 1, y0 + tH + 1, z1 - 1, x2 + 1, y0 + tH + 1, z2 + 1, st(Blocks.STONE_BRICK_SLAB));
			for (int x = x1 - 1; x <= x2 + 1; x++) for (int z = z1 - 1; z <= z2 + 1; z++) {
				if (x == x1 - 1 || x == x2 + 1 || z == z1 - 1 || z == z2 + 1) set(x, y0 + tH + 2, z, st(((x + z) & 1) == 0 ? Blocks.STONE_BRICK_WALL : Blocks.AIR));
			}
			set(x1 + 1, y0 + tH + 2, z1 + 1, st(Blocks.LANTERN));
			ridge = y0 + tH + 3;
		} else if (rt >= 5) {
			ridge = hip(x1, z1, x2, z2, y0 + tH + 1, roofB, fillB);
		} else {
			ridge = gable(x1, z1, x2, z2, y0 + tH + 1, rt <= 2, roofB, fillB);
		}
		// труба
		if (kind == 1 || (h >> 5) % 3 == 0) {
			int cxm = x2 - 1, czm = z1 + 2 + (h >> 7) % 2;
			for (int y = y0 + tH; y <= ridge + 1; y++) set(cxm, y, czm, st(Blocks.BRICKS));
			set(cxm, ridge + 2, czm, st(Blocks.COBBLESTONE_WALL));
		}
		// обстановка
		furnish(x1, z1, x2, z2, floors, kind, north, doorX, h, pal, sx);
		// цветы перед домом
		if ((h >> 2) % 3 != 0) {
			Block fl = pick(FLOWERS, h >> 9);
			for (int t = -1; t <= 1; t += 2) {
				int fx = doorX + t * 2, fz = doorZ + outZ;
				if (fx > x1 && fx < x2 && streetOff(fz) > 1) set(fx, y0 + 1, fz, st(fl));
			}
		}
		// жители
		double nz = north ? z1 + 2.5 : z2 - 1.5;
		String nm = NAMES[hash(lx, lz, 11) % NAMES.length];
		if (kind == 1) spawnNpc("smith", doorX + 0.5, nz, "Кузнец " + nm);
		else if (kind == 2) spawnNpc("merchant", doorX + 0.5, nz, "Торговец " + nm);
		else if ((h >> 10) % 5 < 2) spawnNpc("citizen", doorX + 0.5, (z1 + z2) / 2 + 0.5, pick2(JOBS, h >> 11) + " " + nm);
	}

	private static String pick2(String[] a, int h) { return a[Math.floorMod(h, a.length)]; }

	private void furnish(int x1, int z1, int x2, int z2, int floors, int kind, boolean north, int doorX, int h, int pal, int sx) {
		int backZ = north ? z2 - 1 : z1 + 1, frontZ = north ? z1 + 1 : z2 - 1;
		Block bedB = pick(BEDS, h >> 13), carpetB = pick(CARPETS, h >> 15);
		int midZ = (z1 + z2) / 2;
		// первый этаж
		set(x2 - 1, y0 + 1, frontZ, st(Blocks.CRAFTING_TABLE));
		set(x2 - 1, y0 + 1, backZ, st(kind == 1 ? Blocks.FURNACE : Blocks.BOOKSHELF));
		set(x2 - 2, y0 + 1, backZ, st(Blocks.BARREL));
		set(x2 - 2, y0 + 2, backZ, st(Blocks.LANTERN));
		fill(doorX - 1, y0 + 1, midZ, doorX + 1, y0 + 1, midZ, st(carpetB));
		set(doorX + 2 <= x2 - 1 ? doorX + 2 : doorX - 2, y0 + 1, midZ + 1, st(Blocks.OAK_FENCE));
		set(doorX + 2 <= x2 - 1 ? doorX + 2 : doorX - 2, y0 + 2, midZ + 1, st(Blocks.OAK_PRESSURE_PLATE));
		if (kind == 1) {
			set(x1 + 1, y0 + 1, backZ, st(Blocks.ANVIL));
			set(x1 + 2, y0 + 1, backZ, st(Blocks.BLAST_FURNACE));
			set(x1 + 1, y0 + 1, frontZ, st(Blocks.GRINDSTONE));
		} else if (kind == 2) {
			set(x1 + 1, y0 + 1, backZ, st(Blocks.CHEST));
			set(x1 + 2, y0 + 1, backZ, st(Blocks.BARREL));
			set(x1 + 1, y0 + 1, midZ, st(Blocks.BARREL));
			// навес над входом
			int doorZ = north ? z1 : z2, o = north ? -1 : 1;
			for (int dx = -2; dx <= 2; dx++) set(doorX + dx, y0 + 4, doorZ + o, st(dx % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL));
		} else if (floors == 1) {
			bed(x1 + 1, y0 + 1, backZ, Direction.EAST, bedB);
		}
		// верхние этажи: спальни, сундуки, книги
		for (int k = 1; k < floors; k++) {
			int yf = y0 + k * FH + 1;
			bed(x2 - 1, yf, z1 + 1, Direction.SOUTH, pick(BEDS, (h >> 13) + k));
			set(x2 - 1, yf, z2 - 1, st(Blocks.BARREL));
			set(x2 - 1, yf + 1, z2 - 1, st(Blocks.LANTERN));
			set(x2 - 2, yf, z2 - 1, st(Blocks.CHEST));
			set(x2 - 2, yf, z1 + 1, st(Blocks.BOOKSHELF));
			fill((x1 + x2) / 2, yf, (z1 + z2) / 2, (x1 + x2) / 2 + 1, yf, (z1 + z2) / 2, st(pick(CARPETS, (h >> 15) + k)));
		}
		// подвесные фонари под перекрытиями
		for (int k = 0; k < floors - 1; k++) {
			set((x1 + x2) / 2 + 1, y0 + k * FH + 3, (z1 + z2) / 2 + 1, st(Blocks.LANTERN).with(LanternBlock.HANGING, true));
		}
		if (floors == 1) set((x1 + x2) / 2, y0 + 3, (z1 + z2) / 2 - 1, st(Blocks.AIR));
	}

	// ---------- церковь ----------
	private void church() {
		int x1 = CH_X1, x2 = CH_X2, zT = CH_Z1, zN = 8, z2 = CH_Z2, cx0 = 36;
		BlockState sb = st(Blocks.STONE_BRICKS), msb = st(Blocks.MOSSY_STONE_BRICKS);
		// фундамент и пол
		fill(x1 - 1, y0, zT - 1, x2 + 1, y0, z2 + 1, st(Blocks.STONE_BRICKS));
		fill(x1, y0, zN, x2, y0, z2, st(Blocks.POLISHED_ANDESITE));
		fill(x1 + 3, y0, zT, x1 + 7, y0, zN, st(Blocks.POLISHED_ANDESITE));
		// нава: стены
		for (int y = 1; y <= 9; y++) {
			for (int x = x1; x <= x2; x++) { set(x, y0 + y, zN, hash(x, y, 8) % 9 == 0 ? msb : sb); set(x, y0 + y, z2, hash(x, y, 9) % 9 == 0 ? msb : sb); }
			for (int z = zN; z <= z2; z++) { set(x1, y0 + y, z, hash(z, y, 10) % 9 == 0 ? msb : sb); set(x2, y0 + y, z, hash(z, y, 12) % 9 == 0 ? msb : sb); }
		}
		fill(x1 + 1, y0 + 1, zN + 1, x2 - 1, y0 + 9, z2 - 1, st(Blocks.AIR));
		// контрфорсы
		for (int z = zN + 3; z <= z2; z += 3) for (int y = 1; y <= 8; y++) { set(x1 - 1, y0 + y, z, st(Blocks.STONE_BRICKS)); set(x2 + 1, y0 + y, z, st(Blocks.STONE_BRICKS)); }
		// крыша нефа
		gable(x1, zN + 1, x2, z2, y0 + 10, false, Blocks.DEEPSLATE_TILE_STAIRS, sb);
		// витражи по бокам и в алтарной стене
		for (int z = zN + 3; z <= z2 - 2; z += 3) {
			Block g = pick(GLASS, z);
			for (int y = 3; y <= 7; y++) { set(x1, y0 + y, z, st(g)); set(x2, y0 + y, z, st(g)); }
			set(x1, y0 + 8, z, st(Blocks.GLASS_PANE)); set(x2, y0 + 8, z, st(Blocks.GLASS_PANE));
		}
		for (int y = 3; y <= 8; y++) { set(cx0 - 1, y0 + y, z2, st(y % 2 == 0 ? Blocks.BLUE_STAINED_GLASS_PANE : Blocks.PURPLE_STAINED_GLASS_PANE)); set(cx0, y0 + y, z2, st(Blocks.RED_STAINED_GLASS_PANE)); set(cx0 + 1, y0 + y, z2, st(y % 2 == 0 ? Blocks.BLUE_STAINED_GLASS_PANE : Blocks.PURPLE_STAINED_GLASS_PANE)); }
		set(cx0, y0 + 9, z2, st(Blocks.YELLOW_STAINED_GLASS_PANE));
		// башня
		int tx1 = cx0 - 2, tx2 = cx0 + 2;
		for (int y = 1; y <= 20; y++) {
			for (int x = tx1; x <= tx2; x++) { set(x, y0 + y, zT, hash(x, y, 13) % 8 == 0 ? msb : sb); set(x, y0 + y, zN, hash(x, y, 14) % 8 == 0 ? msb : sb); }
			for (int z = zT; z <= zN; z++) { set(tx1, y0 + y, z, sb); set(tx2, y0 + y, z, sb); }
		}
		fill(tx1 + 1, y0 + 1, zT + 1, tx2 - 1, y0 + 20, zN - 1, st(Blocks.AIR));
		fill(tx1 + 1, y0 + 14, zT + 1, tx2 - 1, y0 + 14, zN - 1, st(Blocks.OAK_PLANKS));
		set(tx1 + 1, y0 + 14, zT + 2, st(Blocks.AIR));
		for (int y = 1; y <= 14; y++) set(tx1 + 1, y0 + y, zT + 2, st(Blocks.LADDER).with(LadderBlock.FACING, Direction.EAST));
		// звонница: открытые арки со всех сторон
		for (int y = 15; y <= 17; y++) {
			set(cx0, y0 + y, zT, st(Blocks.AIR)); set(cx0, y0 + y, zN, st(Blocks.AIR));
			set(tx1, y0 + y, zT + 2, st(Blocks.AIR)); set(tx2, y0 + y, zT + 2, st(Blocks.AIR));
		}
		set(cx0, y0 + 15, zT + 2, st(Blocks.BELL));
		// вход в неф из башни и входная дверь
		for (int x = cx0 - 1; x <= cx0 + 1; x++) for (int y = 1; y <= 4; y++) set(x, y0 + y, zN, st(Blocks.AIR));
		set(cx0, y0 + 1, zT, st(Blocks.AIR)); set(cx0, y0 + 2, zT, st(Blocks.AIR));
		door(cx0, zT, Direction.SOUTH, Blocks.DARK_OAK_DOOR);
		set(cx0, y0 + 3, zT, st(Blocks.STONE_BRICKS));
		set(cx0, y0 + 4, zT - 1, st(Blocks.AIR));
		for (int dz = zT - 1; dz >= 3; dz--) set(cx0, y0, dz, st(Blocks.COBBLESTONE));
		post(cx0 - 2, y0 + 1, zT - 1, 2); post(cx0 + 2, y0 + 1, zT - 1, 2);
		// шпиль
		int top = hip(tx1, zT, tx2, zN, y0 + 21, Blocks.DEEPSLATE_TILE_STAIRS, st(Blocks.DEEPSLATE_TILES));
		set(cx0, top + 1, zT + 2, st(Blocks.LIGHTNING_ROD));
		// внутреннее убранство: ковёр, скамьи, алтарь, свет
		fill(cx0, y0 + 1, zN + 1, cx0, y0 + 1, z2 - 3, st(Blocks.RED_CARPET));
		for (int z = zN + 3; z <= z2 - 5; z += 2) {
			for (int x : new int[]{cx0 - 3, cx0 - 2, cx0 + 2, cx0 + 3}) set(x, y0 + 1, z, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
		}
		fill(cx0 - 3, y0 + 1, z2 - 2, cx0 + 3, y0 + 1, z2 - 1, st(Blocks.STONE_BRICK_SLAB));
		set(cx0, y0 + 2, z2 - 1, st(Blocks.LECTERN));
		set(cx0 - 2, y0 + 2, z2 - 1, st(Blocks.CANDLE)); set(cx0 + 2, y0 + 2, z2 - 1, st(Blocks.CANDLE));
		for (int z = zN + 3; z <= z2 - 3; z += 3) { post(x1 + 1, y0 + 1, z, 2); post(x2 - 1, y0 + 1, z, 2); }
		post(cx0 - 3, y0 + 2, z2 - 2, 2); post(cx0 + 3, y0 + 2, z2 - 2, 2);
		for (int z = zN + 2; z <= z2 - 2; z += 5) set(cx0 - 3, y0 + 9, z, st(Blocks.LANTERN).with(LanternBlock.HANGING, true));
		spawnNpc("citizen", cx0 + 0.5, zN + 5.5, "Священник " + NAMES[hash(idx, 3, 4) % NAMES.length]);
	}

	// ---------- освещение улиц ----------
	/** Фонари вдоль всех улиц сетки (а не только главных) — по свободной полосе рядом с мостовой. */
	private void streetLamps() {
		int kmax = wall / P + 1;
		for (int k = -kmax; k <= kmax; k++) {
			for (int off : new int[]{2, P - 2}) {
				int line = k * P + off;
				for (int t = -(wall - 8); t <= wall - 8; t += 9) {
					lampOk(line, t + Math.floorMod(k, 3));
					lampOk(t + Math.floorMod(k, 3), line);
				}
			}
		}
	}

	private void lampOk(int dx, int dz) {
		if (!in(dx, dz)) return;
		long d2 = (long) dx * dx + (long) dz * dz;
		if (d2 > (long) (wall - 6) * (wall - 6) || d2 < (long) (PLAZA + 1) * (PLAZA + 1)) return;
		if (capital && dx > kx1 - 4 && dx < kx2 + 4 && dz > kz1 - 4 && dz < kz2 + 4) return;
		if (dx >= CH_X1 - 2 && dx <= CH_X2 + 2 && dz >= CH_Z1 - 2 && dz <= CH_Z2 + 2) return;
		if (streetOff(dx) <= 1 && streetOff(dz) <= 1) return;
		if (!w.getBlockState(new BlockPos(cx + dx, y0 + 1, cz + dz)).isAir()) return;
		lamp(dx, dz);
	}

	private void castle() {
		int x1 = kx1, x2 = kx2, z1 = kz1, z2 = kz2, H = 15;
		BlockState sb = st(Blocks.STONE_BRICKS), msb = st(Blocks.MOSSY_STONE_BRICKS);
		fill(x1, y0, z1, x2, y0, z2, st(Blocks.POLISHED_ANDESITE));
		for (int y = 1; y <= H; y++) {
			for (int x = Math.max(x1, lx0); x <= Math.min(x2, lx1); x++) for (int z = Math.max(z1, lz0); z <= Math.min(z2, lz1); z++) {
				if (x == x1 || x == x2 || z == z1 || z == z2) set(x, y0 + y, z, hash(x + y, z, 3) % 8 == 0 ? msb : sb);
			}
		}
		for (int x = Math.max(x1, lx0); x <= Math.min(x2, lx1); x++) for (int z = Math.max(z1, lz0); z <= Math.min(z2, lz1); z++) {
			if ((x == x1 || x == x2 || z == z1 || z == z2) && ((x + z) & 1) == 0) set(x, y0 + H + 1, z, sb);
		}
		fill(x1 + 1, y0 + H, z1 + 1, x2 - 1, y0 + H, z2 - 1, st(Blocks.OAK_PLANKS));
		for (int[] c : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
			fill(c[0] - 2, y0 + 1, c[1] - 2, c[0] + 2, y0 + 24, c[1] + 2, sb);
			fill(c[0] - 1, y0 + 1, c[1] - 1, c[0] + 1, y0 + 23, c[1] + 1, st(Blocks.AIR));
			for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
				if ((Math.abs(a) == 2 || Math.abs(b) == 2) && ((a + b) & 1) == 0) set(c[0] + a, y0 + 25, c[1] + b, sb);
			}
			// свет в башнях: фонари на стенах башни изнутри и наверху
			for (int y = 4; y <= 22; y += 6) set(c[0], y0 + y, c[1], st(Blocks.LANTERN).with(LanternBlock.HANGING, false));
			set(c[0], y0 + 24, c[1], st(Blocks.SEA_LANTERN));
			set(c[0], y0 + 26, c[1], st(Blocks.LANTERN));
		}
		for (int x = -2; x <= 2; x++) for (int y = 1; y <= 5; y++) set(x, y0 + y, z2, st(Blocks.AIR));
		for (int x = x1 + 5; x <= x2 - 5; x += 5) { fill(x, y0 + 7, z1, x, y0 + 10, z1, st(Blocks.GLASS_PANE)); fill(x, y0 + 7, z2, x, y0 + 10, z2, st(Blocks.GLASS_PANE)); }
		for (int z = z1 + 4; z <= z2 - 4; z += 5) for (int s : new int[]{-8, 8}) fill(s, y0 + 1, z, s, y0 + H - 1, z, st(Blocks.POLISHED_ANDESITE));
		fill(0, y0 + 1, z1 + 1, 0, y0 + 1, z2 - 1, st(Blocks.RED_CARPET));
		fill(-1, y0 + 1, z1 + 1, 1, y0 + 1, z1 + 1, st(Blocks.GOLD_BLOCK));
		set(0, y0 + 2, z1 + 1, stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH));
		fill(-1, y0 + 2, z1 + 1, -1, y0 + 5, z1 + 1, st(Blocks.GOLD_BLOCK));
		fill(1, y0 + 2, z1 + 1, 1, y0 + 5, z1 + 1, st(Blocks.GOLD_BLOCK));
		for (int x : new int[]{-4, 4}) for (int z : new int[]{z1 + 4, z2 - 4}) { set(x, y0 + 1, z, st(Blocks.BARREL)); set(x, y0 + 2, z, st(Blocks.LANTERN)); }
		// --- освещение замка ---
		// 1) пол зала: морские фонари заподлицо сеткой 5×5 (под ковром тоже)
		for (int z = z1 + 2; z <= z2 - 2; z += 5) for (int x = x1 + 2; x <= x2 - 2; x += 5) set(x, y0, z, st(Blocks.SEA_LANTERN));
		// 2) подвесные фонари на потолке зала
		for (int z = z1 + 4; z <= z2 - 4; z += 6) for (int x = x1 + 5; x <= x2 - 5; x += 6) set(x, y0 + H - 1, z, st(Blocks.LANTERN).with(LanternBlock.HANGING, true));
		// 3) стойки-светильники вдоль ковра и вдоль стен зала
		for (int z = z1 + 5; z <= z2 - 3; z += 4) { post(-3, y0 + 1, z, 3); post(3, y0 + 1, z, 3); post(x1 + 2, y0 + 1, z, 3); post(x2 - 2, y0 + 1, z, 3); }
		// 4) наружные фонарные столбы вокруг замка
		for (int x = x1 - 3; x <= x2 + 3; x += 6) { lamp(x, z1 - 3); lamp(x, z2 + 3); }
		for (int z = z1 - 3; z <= z2 + 3; z += 6) { lamp(x1 - 3, z); lamp(x2 + 3, z); }
		// 5) огни на зубчатой стене (в проёмах между зубцами)
		for (int x = x1 + 3; x <= x2 - 3; x += 4) { set(x, y0 + H + 1, z1, st(Blocks.LANTERN)); set(x, y0 + H + 1, z2, st(Blocks.LANTERN)); }
		for (int z = z1 + 3; z <= z2 - 3; z += 4) { set(x1, y0 + H + 1, z, st(Blocks.LANTERN)); set(x2, y0 + H + 1, z, st(Blocks.LANTERN)); }
		// факелы у ворот замка
		post(-4, y0 + 1, z2 + 1, 3); post(4, y0 + 1, z2 + 1, 3);
		// дорога от площади к замку
		for (int z = kz2 + 1; z < -PLAZA; z++) for (int x = -3; x <= 3; x++) set(x, y0, z, st(Blocks.POLISHED_ANDESITE));
		for (int z = kz2 + 4; z < -PLAZA - 2; z += 6) { lamp(-4, z); lamp(4, z); }
	}


	// ---------- жители ----------
	private void spawnNpc(String role, double dx, double dz, String name) {
		if (!in((int) Math.floor(dx), (int) Math.floor(dz))) return;
		CitizenEntity e = ModEntities.NPCS.get(role).create(w);
		if (e == null) return;
		e.refreshPositionAndAngles(cx + dx, y0 + 1, cz + dz, (float) ((hash((int) dx, (int) dz, 7) % 360)), 0);
		e.setCustomName(Text.literal(name));
		e.setCustomNameVisible(true);
		if (role.equals("guard")) {
			e.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
			e.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			e.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		}
		if (role.equals("king")) e.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		if (role.equals("smith")) e.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
		w.spawnEntity(e);
	}

	private void spawnNpcs() {
		Random r = new Random(1000L + idx);
		int contK = Cities.CONT[idx];
		if (capital) {
			spawnNpc("king", 0.5, kz1 + 3.5, "Король " + KINGS[(contK * 2 + idx) % KINGS.length]);
			for (double[] g : new double[][]{{-3.5, kz2 - 3}, {4.5, kz2 - 3}, {-4, kz1 + 6}, {5, kz1 + 6}, {-9, kz1 + 12}, {10, kz1 + 12}}) spawnNpc("guard", g[0], g[1], "Королевский стражник");
		}
		for (int[] g : new int[][]{{wall - 4, 4}, {-wall + 4, 4}, {4, wall - 4}, {4, -wall + 4}}) spawnNpc("guard", g[0], g[1], "Стражник ворот");
		// патрули на площади и главных улицах
		int patrols = capital ? 10 : 4;
		for (int i = 0; i < patrols; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = PLAZA + 4 + r.nextDouble() * 18;
			spawnNpc("guard", Math.cos(a) * d, Math.sin(a) * d, "Городской стражник");
		}
		// толпа: главные улицы + боковые улицы сетки + площадь
		int citizens = capital ? 110 : 45;
		int kmax = wall / P + 1;
		for (int i = 0; i < citizens; i++) {
			String nm = JOBS[r.nextInt(JOBS.length)] + " " + NAMES[r.nextInt(NAMES.length)];
			int mode = r.nextInt(3);
			double dx, dz;
			if (mode == 0) { // главные улицы
				double d = (PLAZA + 3) + r.nextDouble() * (wall - PLAZA - 12), off = -1 + r.nextDouble() * 2;
				if (r.nextBoolean()) d = -d;
				if (r.nextBoolean()) { dx = d; dz = off; } else { dx = off; dz = d; }
			} else if (mode == 1) { // боковые улицы
				int k = r.nextInt(2 * kmax + 1) - kmax;
				double along = -(wall - 14) + r.nextDouble() * 2 * (wall - 14), off = k * P - 1 + r.nextDouble() * 2;
				if (r.nextBoolean()) { dx = off; dz = along; } else { dx = along; dz = off; }
			} else { // площадь
				double a = r.nextDouble() * Math.PI * 2, d = 3 + r.nextDouble() * (PLAZA - 5);
				dx = Math.cos(a) * d; dz = Math.sin(a) * d;
			}
			double dd = Math.sqrt(dx * dx + dz * dz);
			if (dd > wall - 8) continue;
			if (capital && dx > kx1 - 3 && dx < kx2 + 3 && dz > kz1 - 3 && dz < kz2 + 3) continue;
			if (dx >= CH_X1 - 1 && dx <= CH_X2 + 1 && dz >= CH_Z1 - 1 && dz <= CH_Z2 + 1) continue;
			spawnNpc("citizen", dx, dz, nm);
		}
	}
}
