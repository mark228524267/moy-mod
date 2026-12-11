package com.arcanum.world;

import com.arcanum.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Random;

/** Вход в подземелье: ступенчатая древняя пирамида с факелами, лестницей и залом, где стоят врата. */
public final class GateBuilder {
	private static final int FL = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
	static final int R = 30;

	private final ServerWorld w;
	private final int idx, ccx, ccz;

	private GateBuilder(ServerWorld w, int idx, int ccx, int ccz) { this.w = w; this.idx = idx; this.ccx = ccx; this.ccz = ccz; }

	/** Строит только ту часть входа, что лежит в чанке (ccx, ccz). Чанк должен быть уже загружен. */
	public static void build(ServerWorld w, int idx, int ccx, int ccz) { new GateBuilder(w, idx, ccx, ccz).run(); }

	private boolean in(int x, int z) { return (x >> 4) == ccx && (z >> 4) == ccz; }

	private void set(int x, int y, int z, BlockState s) {
		if (in(x, z)) w.setBlockState(new BlockPos(x, y, z), s, FL);
	}

	private void run() {
		int cx = Cities.GATE[idx][0], cz = Cities.GATE[idx][1];
		int y0 = Math.max(ContinentTerrain.SEA + 2, ContinentTerrain.height(cx, cz));
		Random r = new Random(7700 + idx);
		// расчистка и основание
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				int x = cx + dx, z = cz + dz;
				if (!in(x, z)) continue;
				int h = ContinentTerrain.height(x, z);
				for (int y = y0 + 1; y <= Math.max(h, y0) + 16; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.AIR.getDefaultState(), FL);
				}
				for (int y = h; y < y0; y++) set(x, y, z, Blocks.DIRT.getDefaultState());
				int ad = Math.max(Math.abs(dx), Math.abs(dz));
				double dist = Math.sqrt(dx * dx + dz * dz);
				int noise = (int) (((x * 73856093) ^ (z * 19349663)) & 3);
				BlockState top = ad <= 13 ? Blocks.COBBLESTONE.getDefaultState()
						: dist <= 22 + noise ? Blocks.MUD.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState();
				set(x, y0, z, top);
				if (ad > 13 && dist <= 22 + noise) { set(x, y0 - 1, z, Blocks.MUD.getDefaultState()); set(x, y0 - 2, z, Blocks.MUD.getDefaultState()); }
			}
		}
		// ступени пирамиды: 6 слоёв по 2 блока высотой
		Block[] mat = {Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS};
		for (int k = 0; k < 6; k++) {
			int half = 11 - 2 * k;
			for (int dy = 0; dy < 2; dy++) {
				int y = y0 + 1 + 2 * k + dy;
				for (int dx = -half; dx <= half; dx++) {
					for (int dz = -half; dz <= half; dz++) {
						boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
						Block b = mat[r.nextInt(mat.length)];
						if (edge && dy == 0 && (Math.abs(dx) + Math.abs(dz)) % 5 == 0) b = Blocks.CHISELED_STONE_BRICKS;
						set(cx + dx, y, cz + dz, b.getDefaultState());
					}
				}
			}
			// мох и лианы на верхней грани слоя
			for (int i = 0; i < half * 3; i++) {
				int dx = r.nextInt(2 * half + 1) - half, dz = r.nextInt(2 * half + 1) - half;
				if (Math.abs(dx) < half && Math.abs(dz) < half) continue;
				set(cx + dx, y0 + 3 + 2 * k, cz + dz, (r.nextBoolean() ? Blocks.MOSS_CARPET : Blocks.AIR).getDefaultState());
			}
			// факелы по углам слоя
			for (int[] c : new int[][]{{-half, -half}, {half, -half}, {-half, half}, {half, half}}) {
				if (k > 4) continue;
				set(cx + c[0], y0 + 3 + 2 * k, cz + c[1], Blocks.STONE_BRICK_WALL.getDefaultState());
				set(cx + c[0], y0 + 4 + 2 * k, cz + c[1], Blocks.TORCH.getDefaultState());
			}
		}
		// резной орнамент над входом (квадраты, как на храме)
		for (int dx = -6; dx <= 6; dx++) for (int dy = 5; dy <= 6; dy++) set(cx + dx, y0 + dy, cz + 7, (((dx + dy) & 1) == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).getDefaultState());
		set(cx, y0 + 13, cz, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
		set(cx, y0 + 14, cz, Blocks.SOUL_LANTERN.getDefaultState());
		// зал со вратами
		for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int y = 1; y <= 4; y++) set(cx + dx, y0 + y, cz + dz, Blocks.AIR.getDefaultState());
		for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) set(cx + dx, y0, cz + dz, (((dx + dz) & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.CHISELED_STONE_BRICKS).getDefaultState());
		// коридор-вход на юг (+z) с лестницей снаружи
		for (int dz = 3; dz <= 12; dz++) for (int dx = -1; dx <= 1; dx++) for (int y = 1; y <= 3; y++) set(cx + dx, y0 + y, cz + dz, Blocks.AIR.getDefaultState());
		for (int dz = 3; dz <= 12; dz++) for (int dx = -1; dx <= 1; dx++) set(cx + dx, y0, cz + dz, Blocks.STONE_BRICKS.getDefaultState());
		for (int dz = 12; dz <= 16; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				set(cx + dx, y0, cz + dz, Blocks.STONE_BRICKS.getDefaultState());
				if (dz >= 14) set(cx + dx, y0, cz + dz, Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.NORTH));
			}
		}
		for (int s : new int[]{-2, 2}) {
			for (int y = 1; y <= 4; y++) set(cx + s, y0 + y, cz + 12, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
			set(cx + s, y0 + 5, cz + 12, Blocks.STONE_BRICK_WALL.getDefaultState());
			set(cx + s, y0 + 6, cz + 12, Blocks.TORCH.getDefaultState());
		}
		for (int dx = -1; dx <= 1; dx++) set(cx + dx, y0 + 4, cz + 12, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
		for (int dz = 5; dz <= 11; dz += 3) { set(cx - 1, y0 + 3, cz + dz, Blocks.WALL_TORCH.getDefaultState().with(net.minecraft.block.WallTorchBlock.FACING, Direction.EAST)); set(cx + 1, y0 + 3, cz + dz, Blocks.WALL_TORCH.getDefaultState().with(net.minecraft.block.WallTorchBlock.FACING, Direction.WEST)); }
		// врата в центре зала
		set(cx, y0 + 1, cz, ModBlocks.DUNGEON_GATE.getDefaultState());
		for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			set(cx + o[0], y0 + 1, cz + o[1], Blocks.CHISELED_DEEPSLATE.getDefaultState());
			set(cx + o[0] * 3, y0 + 1, cz + o[1] * 3, Blocks.SOUL_LANTERN.getDefaultState());
		}
	}
}
