package com.arcanum.world;

import com.arcanum.ModEntities;
import com.arcanum.mob.CitizenEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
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
		houses();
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

	/** Дома: в каждом квартале сетки — 4 дома, двери на ближайшую улицу. Самые близкие к площади — кузницы и лавки. */
	private void houses() {
		int kmax = wall / P + 1;
		List<int[]> lots = lots(kmax);
		for (int i = 0; i < lots.size(); i++) {
			int[] l = lots.get(i);
			int kind = i == 0 || (capital && i == 2) ? 1 : i == 1 || (capital && i == 3) ? 2 : 0;
			house(l[0], l[1], 8, 8, 4 + (hash(l[0], l[1], 9) % 3 == 0 ? 1 : 0), l[2], kind);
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
						out.add(new int[]{lx, lz, sz < 0 ? -1 : 1});
					}
				}
			}
		}
		out.sort((a, b) -> Double.compare((double) a[0] * a[0] + (double) a[1] * a[1], (double) b[0] * b[0] + (double) b[1] * b[1]));
		return out;
	}

	/** kind: 0 — жилой дом, 1 — кузница, 2 — лавка торговца. doorSide: -1 дверь на север, +1 на юг. */
	private void house(int lx, int lz, int wd, int dp, int hh, int doorSide, int kind) {
		int x1 = lx - wd / 2, x2 = x1 + wd - 1, z1 = lz - dp / 2, z2 = z1 + dp - 1;
		if (x2 < lx0 - 2 || x1 > lx1 + 2 || z2 < lz0 - 2 || z1 > lz1 + 2) return;
		BlockState planks = st(kind == 1 ? Blocks.STONE_BRICKS : Blocks.OAK_PLANKS);
		BlockState log = st(Blocks.STRIPPED_OAK_LOG);
		BlockState roofMat = kind == 1 ? Blocks.STONE_BRICK_STAIRS.getDefaultState() : Blocks.DARK_OAK_STAIRS.getDefaultState();
		fill(x1, y0, z1, x2, y0, z2, st(Blocks.SPRUCE_PLANKS));
		for (int y = 1; y <= hh; y++) {
			for (int x = x1; x <= x2; x++) {
				for (int z = z1; z <= z2; z++) {
					boolean edgeX = x == x1 || x == x2, edgeZ = z == z1 || z == z2;
					if (!edgeX && !edgeZ) continue;
					boolean corner = edgeX && edgeZ;
					set(x, y0 + y, z, corner ? log : (y == 1 ? st(Blocks.COBBLESTONE) : planks));
				}
			}
		}
		int doorZ = doorSide < 0 ? z1 : z2, doorX = (x1 + x2) / 2;
		set(doorX, y0 + 1, doorZ, st(Blocks.AIR));
		set(doorX, y0 + 2, doorZ, st(Blocks.AIR));
		set(doorX, y0 + 3, doorZ, st(Blocks.OAK_PLANKS));
		for (int x = x1 + 2; x <= x2 - 2; x += 2) {
			if (x == doorX) continue;
			set(x, y0 + 3, z1, st(Blocks.GLASS_PANE));
			set(x, y0 + 3, z2, st(Blocks.GLASS_PANE));
		}
		for (int z = z1 + 2; z <= z2 - 2; z += 2) { set(x1, y0 + 3, z, st(Blocks.GLASS_PANE)); set(x2, y0 + 3, z, st(Blocks.GLASS_PANE)); }
		int k = 0;
		while (z1 - 1 + k <= z2 + 1 - k) {
			int zn = z1 - 1 + k, zs = z2 + 1 - k, y = y0 + hh + 1 + k;
			for (int x = x1 - 1; x <= x2 + 1; x++) {
				if (zn == zs) set(x, y, zn, st(Blocks.DARK_OAK_PLANKS));
				else {
					set(x, y, zn, roofMat.with(StairsBlock.FACING, Direction.SOUTH));
					set(x, y, zs, roofMat.with(StairsBlock.FACING, Direction.NORTH));
				}
			}
			for (int z = zn + 1; z <= zs - 1; z++) { set(x1, y, z, planks); set(x2, y, z, planks); }
			k++;
		}
		set(x1 + 1, y0 + 1, z1 + 1, st(Blocks.BARREL));
		set(x1 + 1, y0 + 2, z1 + 1, st(Blocks.LANTERN));
		set(x2 - 1, y0 + 1, z1 + 1, st(Blocks.CRAFTING_TABLE));
		set(x2 - 1, y0 + 1, z2 - 1, st(kind == 1 ? Blocks.FURNACE : Blocks.BOOKSHELF));
		if (kind == 1) { set(x1 + 1, y0 + 1, z2 - 1, st(Blocks.ANVIL)); set(x1 + 2, y0 + 1, z2 - 1, st(Blocks.BLAST_FURNACE)); }
		if (kind == 2) { set(x1 + 1, y0 + 1, z2 - 1, st(Blocks.CHEST)); set(x1 + 2, y0 + 1, z2 - 1, st(Blocks.BARREL)); }
		fill(doorX - 1, y0 + 1, (z1 + z2) / 2, doorX + 1, y0 + 1, (z1 + z2) / 2, st(Blocks.RED_CARPET));
		double nz = doorSide < 0 ? z1 + 2.5 : z2 - 1.5;
		String nm = NAMES[hash(lx, lz, 11) % NAMES.length];
		if (kind == 1) spawnNpc("smith", doorX + 0.5, nz, "Кузнец " + nm);
		if (kind == 2) spawnNpc("merchant", doorX + 0.5, nz, "Торговец " + nm);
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
		}
		for (int x = -2; x <= 2; x++) for (int y = 1; y <= 5; y++) set(x, y0 + y, z2, st(Blocks.AIR));
		for (int x = x1 + 5; x <= x2 - 5; x += 5) { fill(x, y0 + 7, z1, x, y0 + 10, z1, st(Blocks.GLASS_PANE)); fill(x, y0 + 7, z2, x, y0 + 10, z2, st(Blocks.GLASS_PANE)); }
		for (int z = z1 + 4; z <= z2 - 4; z += 5) for (int s : new int[]{-8, 8}) fill(s, y0 + 1, z, s, y0 + H - 1, z, st(Blocks.POLISHED_ANDESITE));
		fill(0, y0 + 1, z1 + 1, 0, y0 + 1, z2 - 1, st(Blocks.RED_CARPET));
		fill(-1, y0 + 1, z1 + 1, 1, y0 + 1, z1 + 1, st(Blocks.GOLD_BLOCK));
		set(0, y0 + 2, z1 + 1, stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH));
		fill(-1, y0 + 2, z1 + 1, -1, y0 + 5, z1 + 1, st(Blocks.GOLD_BLOCK));
		fill(1, y0 + 2, z1 + 1, 1, y0 + 5, z1 + 1, st(Blocks.GOLD_BLOCK));
		for (int z = z1 + 4; z <= z2 - 4; z += 6) { set(-8, y0 + H - 1, z, st(Blocks.LANTERN)); set(8, y0 + H - 1, z, st(Blocks.LANTERN)); }
		for (int x : new int[]{-4, 4}) for (int z : new int[]{z1 + 4, z2 - 4}) { set(x, y0 + 1, z, st(Blocks.BARREL)); set(x, y0 + 2, z, st(Blocks.LANTERN)); }
		// дорога от площади к замку
		for (int z = kz2 + 1; z < -PLAZA; z++) for (int x = -3; x <= 3; x++) set(x, y0, z, st(Blocks.POLISHED_ANDESITE));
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
		int citizens = capital ? 40 : 18;
		for (int i = 0; i < citizens; i++) {
			// только на главных улицах, чтобы не оказаться внутри домов
			double d = (PLAZA + 3) + r.nextDouble() * (wall - PLAZA - 12), off = -1 + r.nextDouble() * 2;
			if (r.nextBoolean()) d = -d;
			String nm = NAMES[r.nextInt(NAMES.length)];
			if (r.nextBoolean()) spawnNpc("citizen", d, off, "Горожанин " + nm);
			else spawnNpc("citizen", off, d, "Горожанин " + nm);
		}
	}
}
