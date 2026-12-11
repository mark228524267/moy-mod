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
	private static final int R = 20;

	private static void set(ServerWorld w, int x, int y, int z, BlockState s) { w.setBlockState(new BlockPos(x, y, z), s, FL); }

	public static void build(ServerWorld w, int idx) {
		int cx = Cities.GATE[idx][0], cz = Cities.GATE[idx][1];
		for (int x = -R; x <= R; x += 16) for (int z = -R; z <= R + 16; z += 16) w.getChunk((cx + x) >> 4, (cz + z) >> 4);
		int y0 = Math.max(ContinentTerrain.SEA + 2, ContinentTerrain.height(cx, cz));
		Random r = new Random(7700 + idx);
		// расчистка и основание
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R + 2; dz++) {
				int x = cx + dx, z = cz + dz;
				int h = ContinentTerrain.height(x, z);
				for (int y = y0 + 1; y <= Math.max(h, y0) + 16; y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.AIR.getDefaultState(), FL);
				}
				for (int y = h; y < y0; y++) set(w, x, y, z, Blocks.DIRT.getDefaultState());
				set(w, x, y0, z, (Math.max(Math.abs(dx), Math.abs(dz)) <= 13 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT).getDefaultState());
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
						set(w, cx + dx, y, cz + dz, b.getDefaultState());
					}
				}
			}
			// мох и лианы на верхней грани слоя
			for (int i = 0; i < half * 3; i++) {
				int dx = r.nextInt(2 * half + 1) - half, dz = r.nextInt(2 * half + 1) - half;
				if (Math.abs(dx) < half && Math.abs(dz) < half) continue;
				set(w, cx + dx, y0 + 3 + 2 * k, cz + dz, (r.nextBoolean() ? Blocks.MOSS_CARPET : Blocks.AIR).getDefaultState());
			}
			// факелы по углам слоя
			for (int[] c : new int[][]{{-half, -half}, {half, -half}, {-half, half}, {half, half}}) {
				if (k > 4) continue;
				set(w, cx + c[0], y0 + 3 + 2 * k, cz + c[1], Blocks.STONE_BRICK_WALL.getDefaultState());
				set(w, cx + c[0], y0 + 4 + 2 * k, cz + c[1], Blocks.TORCH.getDefaultState());
			}
		}
		// резной орнамент над входом (квадраты, как на храме)
		for (int dx = -6; dx <= 6; dx++) for (int dy = 5; dy <= 6; dy++) set(w, cx + dx, y0 + dy, cz + 7, (((dx + dy) & 1) == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).getDefaultState());
		set(w, cx, y0 + 13, cz, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
		set(w, cx, y0 + 14, cz, Blocks.SOUL_LANTERN.getDefaultState());
		// зал со вратами
		for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int y = 1; y <= 4; y++) set(w, cx + dx, y0 + y, cz + dz, Blocks.AIR.getDefaultState());
		for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) set(w, cx + dx, y0, cz + dz, (((dx + dz) & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.CHISELED_STONE_BRICKS).getDefaultState());
		// коридор-вход на юг (+z) с лестницей снаружи
		for (int dz = 3; dz <= 12; dz++) for (int dx = -1; dx <= 1; dx++) for (int y = 1; y <= 3; y++) set(w, cx + dx, y0 + y, cz + dz, Blocks.AIR.getDefaultState());
		for (int dz = 3; dz <= 12; dz++) for (int dx = -1; dx <= 1; dx++) set(w, cx + dx, y0, cz + dz, Blocks.STONE_BRICKS.getDefaultState());
		for (int dz = 12; dz <= 16; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				set(w, cx + dx, y0, cz + dz, Blocks.STONE_BRICKS.getDefaultState());
				if (dz >= 14) set(w, cx + dx, y0, cz + dz, Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.NORTH));
			}
		}
		for (int s : new int[]{-2, 2}) {
			for (int y = 1; y <= 4; y++) set(w, cx + s, y0 + y, cz + 12, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
			set(w, cx + s, y0 + 5, cz + 12, Blocks.STONE_BRICK_WALL.getDefaultState());
			set(w, cx + s, y0 + 6, cz + 12, Blocks.TORCH.getDefaultState());
		}
		for (int dx = -1; dx <= 1; dx++) set(w, cx + dx, y0 + 4, cz + 12, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
		for (int dz = 5; dz <= 11; dz += 3) { set(w, cx - 1, y0 + 3, cz + dz, Blocks.WALL_TORCH.getDefaultState().with(net.minecraft.block.WallTorchBlock.FACING, Direction.EAST)); set(w, cx + 1, y0 + 3, cz + dz, Blocks.WALL_TORCH.getDefaultState().with(net.minecraft.block.WallTorchBlock.FACING, Direction.WEST)); }
		// врата в центре зала
		set(w, cx, y0 + 1, cz, ModBlocks.DUNGEON_GATE.getDefaultState());
		for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			set(w, cx + o[0], y0 + 1, cz + o[1], Blocks.CHISELED_DEEPSLATE.getDefaultState());
			set(w, cx + o[0] * 3, y0 + 1, cz + o[1] * 3, Blocks.SOUL_LANTERN.getDefaultState());
		}
	}
}
