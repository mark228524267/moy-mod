package com.arcanum.world;

import com.arcanum.ModBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Руины у входа в подземелье: каменная площадка, колонны и портал-врата. */
public final class GateBuilder {
	private static final int FL = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

	public static void build(ServerWorld w, int idx) {
		int cx = Cities.GATE[idx][0], cz = Cities.GATE[idx][1];
		w.getChunk(cx >> 4, cz >> 4);
		w.getChunk((cx + 12) >> 4, (cz + 12) >> 4);
		w.getChunk((cx - 12) >> 4, (cz - 12) >> 4);
		int y0 = Math.max(ContinentTerrain.SEA + 2, ContinentTerrain.height(cx, cz));
		for (int dx = -9; dx <= 9; dx++) {
			for (int dz = -9; dz <= 9; dz++) {
				if (dx * dx + dz * dz > 81) continue;
				int h = ContinentTerrain.height(cx + dx, cz + dz);
				for (int y = y0 + 1; y <= Math.max(h, y0) + 12; y++) {
					BlockPos p = new BlockPos(cx + dx, y, cz + dz);
					if (!w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.AIR.getDefaultState(), FL);
				}
				for (int y = h + 1; y < y0; y++) w.setBlockState(new BlockPos(cx + dx, y, cz + dz), Blocks.DIRT.getDefaultState(), FL);
				boolean slab = Math.abs(dx) <= 5 && Math.abs(dz) <= 5;
				w.setBlockState(new BlockPos(cx + dx, y0, cz + dz),
						(slab ? (((dx + dz) & 1) == 0 ? Blocks.STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS) : Blocks.COARSE_DIRT).getDefaultState(), FL);
			}
		}
		for (int[] c : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}, {-5, 0}, {5, 0}}) {
			int h = 4 + Math.abs(c[0] * 7 + c[1] * 3) % 3;
			for (int y = 1; y <= h; y++) w.setBlockState(new BlockPos(cx + c[0], y0 + y, cz + c[1]), (y == h ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).getDefaultState(), FL);
		}
		w.setBlockState(new BlockPos(cx, y0 + 1, cz), ModBlocks.DUNGEON_GATE.getDefaultState(), FL);
		for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			w.setBlockState(new BlockPos(cx + o[0], y0 + 1, cz + o[1]), Blocks.CHISELED_DEEPSLATE.getDefaultState(), FL);
			w.setBlockState(new BlockPos(cx + o[0] * 2, y0 + 1, cz + o[1] * 2), Blocks.SOUL_LANTERN.getDefaultState(), FL);
		}
	}
}
