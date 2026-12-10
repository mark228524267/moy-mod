package com.arcanum.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Генератор мира «Материк»: один большой остров неправильной формы посреди океана. */
public class ContinentGenerator extends ChunkGenerator {
	public static final MapCodec<ContinentGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.getBiomeSource())
	).apply(i, i.stable(ContinentGenerator::new)));

	private static final int MIN_Y = -64, HEIGHT = 384;

	public ContinentGenerator(BiomeSource biomeSource) {
		super(biomeSource);
	}

	@Override
	public MapCodec<? extends ChunkGenerator> getCodec() { return CODEC; }

	/** Блок на высоте y в колонке с высотой поверхности h и биомом biome (null — воздух). */
	static BlockState stateAt(int y, int h, int biome) {
		if (y == MIN_Y) return Blocks.BEDROCK.getDefaultState();
		boolean under = h < ContinentTerrain.SEA;
		if (y > h) return y <= ContinentTerrain.SEA ? Blocks.WATER.getDefaultState() : null;
		int depth = h - y;
		if (depth == 0) {
			if (under) return h > ContinentTerrain.SEA - 6 ? Blocks.SAND.getDefaultState() : Blocks.GRAVEL.getDefaultState();
			return switch (biome) {
				case ContinentTerrain.BEACH, ContinentTerrain.DESERT -> Blocks.SAND.getDefaultState();
				case ContinentTerrain.MOUNTAINS -> h > 140 ? Blocks.SNOW_BLOCK.getDefaultState() : Blocks.STONE.getDefaultState();
				default -> Blocks.GRASS_BLOCK.getDefaultState();
			};
		}
		if (depth <= 3) {
			if (under) return Blocks.GRAVEL.getDefaultState();
			return switch (biome) {
				case ContinentTerrain.BEACH, ContinentTerrain.DESERT -> Blocks.SAND.getDefaultState();
				case ContinentTerrain.MOUNTAINS -> Blocks.STONE.getDefaultState();
				default -> Blocks.DIRT.getDefaultState();
			};
		}
		return y < 0 ? Blocks.DEEPSLATE.getDefaultState() : Blocks.STONE.getDefaultState();
	}

	@Override
	public CompletableFuture<Chunk> populateNoise(Blender blender, NoiseConfig noiseConfig, StructureAccessor structureAccessor, Chunk chunk) {
		ChunkPos cp = chunk.getPos();
		BlockPos.Mutable m = new BlockPos.Mutable();
		Heightmap floor = chunk.getHeightmap(Heightmap.Type.OCEAN_FLOOR_WG);
		Heightmap surf = chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE_WG);
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = cp.getStartX() + lx, z = cp.getStartZ() + lz;
				int h = ContinentTerrain.height(x, z);
				int biome = ContinentTerrain.biome(x, z);
				int top = Math.max(h, ContinentTerrain.SEA);
				for (int y = MIN_Y; y <= top; y++) {
					BlockState st = stateAt(y, h, biome);
					if (st == null) continue;
					chunk.setBlockState(m.set(x, y, z), st, false);
					floor.trackUpdate(lx, y, lz, st);
					surf.trackUpdate(lx, y, lz, st);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noiseConfig, Chunk chunk) {}

	@Override
	public void carve(ChunkRegion chunkRegion, long seed, NoiseConfig noiseConfig, BiomeAccess biomeAccess,
					  StructureAccessor structureAccessor, Chunk chunk, GenerationStep.Carver carverStep) {}

	@Override
	public void populateEntities(ChunkRegion region) {
		ChunkPos cp = region.getCenterPos();
		SpawnHelper.populateEntities(region, region.getBiome(cp.getStartPos().withY(region.getTopY() - 1)), cp, region.getRandom());
	}

	@Override public int getWorldHeight() { return HEIGHT; }
	@Override public int getSeaLevel() { return ContinentTerrain.SEA; }
	@Override public int getMinimumY() { return MIN_Y; }

	@Override
	public int getHeight(int x, int z, Heightmap.Type heightmap, HeightLimitView world, NoiseConfig noiseConfig) {
		int h = ContinentTerrain.height(x, z);
		boolean water = heightmap.getBlockPredicate().test(Blocks.WATER.getDefaultState());
		return (water ? Math.max(h, ContinentTerrain.SEA) : h) + 1;
	}

	@Override
	public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView world, NoiseConfig noiseConfig) {
		int h = ContinentTerrain.height(x, z), biome = ContinentTerrain.biome(x, z);
		BlockState[] states = new BlockState[world.getHeight()];
		for (int i = 0; i < states.length; i++) {
			BlockState st = stateAt(world.getBottomY() + i, h, biome);
			states[i] = st == null ? Blocks.AIR.getDefaultState() : st;
		}
		return new VerticalBlockSample(world.getBottomY(), states);
	}

	@Override
	public void getDebugHudText(List<String> text, NoiseConfig noiseConfig, BlockPos pos) {}

	/** Верхний мир этого сервера использует материковый генератор? */
	public static boolean isContinent(ServerWorld w) {
		return w.getChunkManager().getChunkGenerator() instanceof ContinentGenerator;
	}
}
