package com.arcanum.mob;

import com.arcanum.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;

import java.util.List;

/**
 * Мобы Arcanum появляются ТОЛЬКО в шахтах (структуры «mineshaft» и «mineshaft_mesa»).
 * Ванильный спавн для них не регистрируется — вместо него этот спавнер.
 */
public final class MineSpawner {
	private static final List<Identifier> MINES = List.of(
			Identifier.ofVanilla("mineshaft"), Identifier.ofVanilla("mineshaft_mesa"));
	private static final int MAX_NEAR = 7;

	public static void init() {
		ServerTickEvents.END_WORLD_TICK.register(MineSpawner::tick);
	}

	/** true, если точка лежит внутри одного из кусков (коридор, комната...) заброшенной шахты. */
	public static boolean inMine(ServerWorld w, BlockPos pos) {
		var reg = w.getRegistryManager().get(RegistryKeys.STRUCTURE);
		for (Identifier id : MINES) {
			Structure s = reg.get(RegistryKey.of(RegistryKeys.STRUCTURE, id));
			if (s == null) continue;
			StructureStart start = w.getStructureAccessor().getStructureContaining(pos, s);
			if (start.hasChildren()) {
				for (StructurePiece piece : start.getChildren()) {
					if (piece.getBoundingBox().expand(1).contains(pos)) return true;
				}
			}
		}
		return false;
	}

	private static EntityType<?> pick(net.minecraft.util.math.random.Random r) {
		int n = r.nextInt(100);
		return n < 35 ? ModEntities.STONE_MINER : n < 60 ? ModEntities.CRYSTAL_SPIDER : n < 80 ? ModEntities.TARANTULA : ModEntities.MINE_WRAITH;
	}

	private static void tick(ServerWorld w) {
		if (w.getRegistryKey() != World.OVERWORLD || w.getTime() % 100 != 0) return;
		if (w.getDifficulty() == Difficulty.PEACEFUL) return;
		for (ServerPlayerEntity p : w.getPlayers()) {
			if (p.isSpectator() || !inMine(w, p.getBlockPos())) continue;
			int near = w.getEntitiesByClass(MobEntity.class, p.getBoundingBox().expand(40), e -> e instanceof MineMob).size();
			for (int i = 0; i < 8 && near < MAX_NEAR; i++) {
				BlockPos c = p.getBlockPos().add(w.random.nextBetween(-18, 18), w.random.nextBetween(-4, 4), w.random.nextBetween(-18, 18));
				if (c.getSquaredDistance(p.getPos()) < 100) continue; // не ближе 10 блоков
				if (!w.isAir(c) || !w.isAir(c.up())) continue;
				if (!w.getBlockState(c.down()).isSolidBlock(w, c.down())) continue;
				if (w.isSkyVisible(c) || w.getLightLevel(LightType.BLOCK, c) > 7) continue;
				if (!inMine(w, c)) continue;
				if (pick(w.random).spawn(w, c, SpawnReason.NATURAL) != null) near++;
			}
		}
	}
}
