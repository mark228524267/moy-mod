package com.arcanum.world;

import com.arcanum.ModEntities;
import com.arcanum.mob.CitizenEntity;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.SlabType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Random;

/** Строит средневековый город: стена, 4 ворот, площадь с колодцем, замок короля, дома, кузница и лавка торговца. */
public final class CityBuilder {
	private static final int FL = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
	private static final int R = 52;          // радиус расчищаемой площадки
	private static final int WALL = 45;       // радиус городской стены
	private static final String[] NAMES = {"Ратибор", "Добрыня", "Борислав", "Гродо", "Милан", "Светозар", "Вальтер", "Эдгар", "Гавриил", "Тихон",
			"Ярополк", "Лукьян", "Арно", "Бертран", "Орсон", "Фома", "Радим", "Гэвин"};

	private final ServerWorld w;
	private final int cx, cz, y0;
	private final Random rnd;
	private final int idx;

	private CityBuilder(ServerWorld w, int idx) {
		this.w = w;
		this.idx = idx;
		this.cx = Cities.CITY[idx][0];
		this.cz = Cities.CITY[idx][1];
		int sum = 0;
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) sum += ContinentTerrain.height(cx + dx * 30, cz + dz * 30);
		this.y0 = Math.max(ContinentTerrain.SEA + 2, Math.round(sum / 9f));
		this.rnd = new Random(1000 + idx);
	}

	public static void build(ServerWorld w, int idx) {
		new CityBuilder(w, idx).run();
	}

	// ---------- примитивы ----------
	private void set(int dx, int y, int dz, BlockState s) { w.setBlockState(new BlockPos(cx + dx, y, cz + dz), s, FL); }
	private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
			for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
				for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, s);
	}
	private static BlockState st(Block b) { return b.getDefaultState(); }
	private static BlockState stairs(Block b, Direction f) { return b.getDefaultState().with(StairsBlock.FACING, f); }
	private BlockState cobble() {
		int r = rnd.nextInt(10);
		return st(r < 5 ? Blocks.COBBLESTONE : r < 8 ? Blocks.GRAVEL : Blocks.ANDESITE);
	}

	private void run() {
		// 1. подгружаем и расчищаем площадку
		for (int x = -R; x <= R; x += 16) for (int z = -R; z <= R; z += 16) w.getChunk((cx + x) >> 4, (cz + z) >> 4);
		w.getChunk((cx - R) >> 4, (cz - R) >> 4);
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				if (dx * dx + dz * dz > R * R) continue;
				int x = cx + dx, z = cz + dz;
				int h = ContinentTerrain.height(x, z);
				for (int y = y0 + 1; y <= Math.max(h, y0) + 14; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.AIR.getDefaultState(), FL);
				}
				for (int y = Math.min(h, y0) - 0; y <= y0 - 1; y++) {
					if (y > h) w.setBlockState(new BlockPos(x, y, z), st(Blocks.DIRT), FL);
				}
				w.setBlockState(new BlockPos(x, y0, z), st(dx * dx + dz * dz <= WALL * WALL ? Blocks.GRASS_BLOCK : Blocks.GRASS_BLOCK), FL);
			}
		}
		// 2. улицы и площадь
		for (int dx = -WALL; dx <= WALL; dx++) {
			for (int dz = -WALL; dz <= WALL; dz++) {
				if (dx * dx + dz * dz > (WALL - 1) * (WALL - 1)) continue;
				boolean street = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
				boolean plaza = dx * dx + dz * dz <= 12 * 12;
				if (plaza) set(dx, y0, dz, st(((dx + dz) & 1) == 0 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE));
				else if (street) set(dx, y0, dz, cobble());
			}
		}
		// 3. стена с воротами
		for (int dx = -WALL - 2; dx <= WALL + 2; dx++) {
			for (int dz = -WALL - 2; dz <= WALL + 2; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 < WALL * WALL || d2 > (WALL + 2) * (WALL + 2)) continue;
				boolean gate = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
				for (int y = 1; y <= 8; y++) {
					if (gate && y <= 5) continue;
					set(dx, y0 + y, dz, st(y == 8 && ((dx + dz) & 1) == 0 ? Blocks.AIR : Blocks.STONE_BRICKS));
				}
			}
		}
		for (int[] g : new int[][]{{WALL + 1, 0}, {-WALL - 1, 0}, {0, WALL + 1}, {0, -WALL - 1}}) {
			for (int s : new int[]{-5, 5}) {
				int tx = g[0] == 0 ? s : g[0], tz = g[1] == 0 ? s : g[1];
				fill(tx - 2, y0 + 1, tz - 2, tx + 2, y0 + 13, tz + 2, st(Blocks.STONE_BRICKS));
				fill(tx - 1, y0 + 14, tz - 1, tx + 1, y0 + 14, tz + 1, st(Blocks.STONE_BRICK_SLAB));
				set(tx, y0 + 6, tz + (g[1] == 0 ? 0 : (g[1] > 0 ? -3 : 3)), st(Blocks.LANTERN));
			}
		}
		// 4. колодец на площади
		fill(-1, y0, -1, 1, y0, 1, st(Blocks.COBBLESTONE));
		set(0, y0, 0, st(Blocks.WATER));
		for (int[] p : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) fill(p[0], y0 + 1, p[1], p[0], y0 + 3, p[1], st(Blocks.OAK_FENCE));
		fill(-1, y0 + 4, -1, 1, y0 + 4, 1, st(Blocks.SPRUCE_SLAB));
		// 5. фонари вдоль улиц
		for (int t = 8; t < WALL - 3; t += 8) {
			for (int s : new int[]{-1, 1}) {
				lamp(t, 3 * s); lamp(-t, 3 * s); lamp(3 * s, t); lamp(3 * s, -t);
			}
		}
		// 6. замок короля (север)
		castle();
		// 7. дома
		int[][] lots = {{-12, 14}, {12, 14}, {-24, 14}, {24, 14}, {-36, 14}, {36, 14}, {-12, 28}, {12, 28}, {-24, 28}, {24, 28},
				{-12, -14}, {12, -14}, {-24, -14}, {24, -14}, {-36, -14}, {36, -14}};
		for (int i = 0; i < lots.length; i++) {
			int lx = lots[i][0], lz = lots[i][1];
			if (lx * lx + lz * lz > (WALL - 6) * (WALL - 6) || (lz < 0 && Math.abs(lx) < 16 && lz < -17)) continue;
			int wd = 7 + rnd.nextInt(3), dp = 6 + rnd.nextInt(2), hh = 4;
			house(lx, lz, wd, dp, hh, lz > 0 ? -1 : 1, i == 0 ? 1 : i == 1 ? 2 : 0);
		}
		// 8. жители
		spawnNpcs();
	}

	private void lamp(int dx, int dz) {
		fill(dx, y0 + 1, dz, dx, y0 + 3, dz, st(Blocks.OAK_FENCE));
		set(dx, y0 + 4, dz, st(Blocks.LANTERN));
	}

	/** kind: 0 — жилой дом, 1 — кузница, 2 — лавка торговца. doorSide: -1 дверь на север, +1 на юг. */
	private void house(int lx, int lz, int wd, int dp, int hh, int doorSide, int kind) {
		int x1 = lx - wd / 2, x2 = x1 + wd - 1, z1 = lz - dp / 2, z2 = z1 + dp - 1;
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
					BlockState s = corner ? log : (y == 1 ? st(Blocks.COBBLESTONE) : planks);
					set(x, y0 + y, z, s);
				}
			}
		}
		// дверной проём
		int doorZ = doorSide < 0 ? z1 : z2, doorX = (x1 + x2) / 2;
		set(doorX, y0 + 1, doorZ, st(Blocks.AIR));
		set(doorX, y0 + 2, doorZ, st(Blocks.AIR));
		set(doorX, y0 + 3, doorZ, st(Blocks.OAK_PLANKS));
		// окна
		for (int x = x1 + 2; x <= x2 - 2; x += 2) {
			if (x == doorX) continue;
			set(x, y0 + 3, z1, st(Blocks.GLASS_PANE));
			set(x, y0 + 3, z2, st(Blocks.GLASS_PANE));
		}
		for (int z = z1 + 2; z <= z2 - 2; z += 2) { set(x1, y0 + 3, z, st(Blocks.GLASS_PANE)); set(x2, y0 + 3, z, st(Blocks.GLASS_PANE)); }
		// двускатная крыша вдоль X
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
			// фронтоны
			for (int z = zn + 1; z <= zs - 1; z++) { set(x1, y, z, planks); set(x2, y, z, planks); }
			k++;
		}
		// обстановка
		set(x1 + 1, y0 + 1, z1 + 1, st(Blocks.BARREL));
		set(x1 + 1, y0 + 2, z1 + 1, st(Blocks.LANTERN));
		set(x2 - 1, y0 + 1, z1 + 1, st(Blocks.CRAFTING_TABLE));
		set(x2 - 1, y0 + 1, z2 - 1, st(kind == 1 ? Blocks.FURNACE : Blocks.BOOKSHELF));
		if (kind == 1) { set(x1 + 1, y0 + 1, z2 - 1, st(Blocks.ANVIL)); set(x1 + 2, y0 + 1, z2 - 1, st(Blocks.BLAST_FURNACE)); }
		if (kind == 2) { set(x1 + 1, y0 + 1, z2 - 1, st(Blocks.CHEST)); set(x1 + 2, y0 + 1, z2 - 1, st(Blocks.BARREL)); }
		fill(doorX - 1, y0 + 1, (z1 + z2) / 2, doorX + 1, y0 + 1, (z1 + z2) / 2, st(Blocks.RED_CARPET));
		int sx = doorX, sz = doorSide < 0 ? z1 + 2 : z2 - 2;
		if (kind == 1) spawnNpc("smith", sx + 0.5, sz + 0.5, "Кузнец " + NAMES[rnd.nextInt(NAMES.length)]);
		if (kind == 2) spawnNpc("merchant", sx + 0.5, sz + 0.5, "Торговец " + NAMES[rnd.nextInt(NAMES.length)]);
	}

	private void castle() {
		int x1 = -14, x2 = 14, z1 = -41, z2 = -23, H = 13;
		BlockState sb = st(Blocks.STONE_BRICKS), msb = st(Blocks.MOSSY_STONE_BRICKS);
		fill(x1, y0, z1, x2, y0, z2, st(Blocks.POLISHED_ANDESITE));
		for (int y = 1; y <= H; y++) {
			for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
				if (x == x1 || x == x2 || z == z1 || z == z2) set(x, y0 + y, z, rnd.nextInt(8) == 0 ? msb : sb);
			}
		}
		// зубцы
		for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
			if ((x == x1 || x == x2 || z == z1 || z == z2) && ((x + z) & 1) == 0) set(x, y0 + H + 1, z, sb);
		}
		fill(x1 + 1, y0 + H, z1 + 1, x2 - 1, y0 + H, z2 - 1, st(Blocks.OAK_PLANKS));
		// башни по углам
		for (int[] c : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
			fill(c[0] - 2, y0 + 1, c[1] - 2, c[0] + 2, y0 + 20, c[1] + 2, sb);
			fill(c[0] - 1, y0 + 1, c[1] - 1, c[0] + 1, y0 + 19, c[1] + 1, st(Blocks.AIR));
			for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
				if ((Math.abs(a) == 2 || Math.abs(b) == 2) && ((a + b) & 1) == 0) set(c[0] + a, y0 + 21, c[1] + b, sb);
			}
		}
		// ворота замка (на юг, к площади)
		for (int x = -1; x <= 1; x++) for (int y = 1; y <= 4; y++) set(x, y0 + y, z2, st(Blocks.AIR));
		// окна
		for (int x = x1 + 4; x <= x2 - 4; x += 4) { fill(x, y0 + 6, z1, x, y0 + 8, z1, st(Blocks.GLASS_PANE)); fill(x, y0 + 6, z2, x, y0 + 8, z2, st(Blocks.GLASS_PANE)); }
		// зал: колонны, ковёр, трон
		for (int z = z1 + 3; z <= z2 - 3; z += 4) for (int s : new int[]{-6, 6}) fill(s, y0 + 1, z, s, y0 + H - 1, z, st(Blocks.POLISHED_ANDESITE));
		fill(0, y0 + 1, z1 + 1, 0, y0 + 1, z2 - 1, st(Blocks.RED_CARPET));
		fill(-1, y0 + 1, z1 + 1, 1, y0 + 1, z1 + 1, st(Blocks.GOLD_BLOCK));
		set(0, y0 + 2, z1 + 1, stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH));
		fill(-1, y0 + 2, z1 + 1, -1, y0 + 4, z1 + 1, st(Blocks.GOLD_BLOCK));
		fill(1, y0 + 2, z1 + 1, 1, y0 + 4, z1 + 1, st(Blocks.GOLD_BLOCK));
		for (int z = z1 + 3; z <= z2 - 3; z += 6) { set(-6, y0 + H - 1, z, st(Blocks.LANTERN)); set(6, y0 + H - 1, z, st(Blocks.LANTERN)); }
		for (int x : new int[]{-3, 3}) for (int z : new int[]{z1 + 3, z2 - 3}) { set(x, y0 + 1, z, st(Blocks.BARREL)); set(x, y0 + 2, z, st(Blocks.LANTERN)); }
	}

	// ---------- жители ----------
	private CitizenEntity spawnNpc(String role, double dx, double dz, String name) {
		CitizenEntity e = ModEntities.NPCS.get(role).create(w);
		if (e == null) return null;
		e.refreshPositionAndAngles(cx + dx, y0 + 1, cz + dz, rnd.nextFloat() * 360f, 0);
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
		return e;
	}

	private void spawnNpcs() {
		spawnNpc("king", 0.5, -38.5, "Король " + new String[]{"Аларик", "Годфрид", "Владимир", "Эдмунд", "Ростислав", "Фридрих", "Эльдар"}[idx % 7]);
		for (double[] g : new double[][]{{-2.5, -26}, {3.5, -26}, {-3, -36}, {4, -36}}) spawnNpc("guard", g[0], g[1], "Стражник");
		for (int[] g : new int[][]{{WALL - 4, 4}, {-WALL + 4, 4}, {4, WALL - 4}, {4, -WALL + 4}}) spawnNpc("guard", g[0], g[1], "Стражник ворот");
		for (int i = 0; i < 8; i++) {
			double a = rnd.nextDouble() * Math.PI * 2, r = 5 + rnd.nextDouble() * 20;
			spawnNpc("citizen", Math.cos(a) * r, Math.sin(a) * r, "Горожанин " + NAMES[rnd.nextInt(NAMES.length)]);
		}
	}
}
