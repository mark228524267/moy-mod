package com.arcanum.world;

import com.arcanum.ModEntities;
import com.arcanum.ModGear;
import com.arcanum.ModItems;
import com.arcanum.gear.Relics;
import com.arcanum.mob.BossAttacks;
import com.arcanum.mob.DungeonMob;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Чудеса света вокруг первой столицы: Древо мира, Парящие острова и Цитадель демонов. */
public final class Landmarks {
	private static final int CX = Cities.CITY[0][0], CZ = Cities.CITY[0][1];
	private static final int[][] POS = {{CX - 260, CZ}, {CX - 230, CZ + 240}, {CX + 250, CZ - 205}};
	private static final String[] NAME = {"Древо мира", "Парящие острова", "Цитадель демонов"};

	/** Что сейчас строится: список блоков и сколько уже поставлено. */
	private static List<Map.Entry<BlockPos, BlockState>> plan;
	private static final List<BlockPos> CHESTS = new ArrayList<>();
	private static int current = -1, done = 0;

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Landmarks::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> { plan = null; current = -1; });
	}

	private static void tick(MinecraftServer server) {
		ServerWorld w = server.getOverworld();
		if (!ContinentGenerator.isContinent(w)) return;
		WorldState st = WorldState.get(server);
		if (plan == null) {
			if (server.getTicks() % 40 != 0) return;
			for (int i = 0; i < POS.length; i++) {
				if (st.has(doneKey(i)) || !playerNear(w, i)) continue;
				prepare(w, st, i);
				return;
			}
			return;
		}
		int placed = 0, scanned = 0;
		while (done < plan.size() && placed < 500 && scanned < 8000) {
			Map.Entry<BlockPos, BlockState> e = plan.get(done++);
			scanned++;
			BlockState now = w.getBlockState(e.getKey());
			if (now == e.getValue() || (e.getValue().isAir() && now.isAir())) continue;
			w.setBlockState(e.getKey(), e.getValue(), Block.NOTIFY_LISTENERS);
			placed++;
		}
		if (done >= plan.size()) finish(w, st);
	}

	/** Древо перестроено заново, поэтому у него новый ключ. */
	private static String doneKey(int i) {
		return (i == 0 ? "lm2_done" : "lm_done") + i;
	}

	private static boolean playerNear(ServerWorld w, int i) {
		for (ServerPlayerEntity p : w.getPlayers()) {
			double dx = p.getX() - POS[i][0], dz = p.getZ() - POS[i][1];
			if (dx * dx + dz * dz < 300 * 300) return true;
		}
		return false;
	}

	private static void prepare(ServerWorld w, WorldState st, int i) {
		int x = POS[i][0], z = POS[i][1];
		// высоту запоминаем до стройки, чтобы после перезахода не строить этажом выше
		String prefix = "lm_y" + i + ":";
		List<String> saved = st.withPrefix(prefix);
		int y;
		if (saved.isEmpty()) {
			w.getChunk(x >> 4, z >> 4);
			y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
			st.add(prefix + y);
		} else {
			y = Integer.parseInt(saved.get(0).substring(prefix.length()));
		}
		Map<BlockPos, BlockState> map = new LinkedHashMap<>();
		CHESTS.clear();
		Random r = Random.create(9000L + i);
		if (i == 0) worldTree(map, x, y, z);
		else if (i == 1) islands(w, map, r, x, Math.max(150, y + 45), z);
		else citadel(map, r, x, y, z);
		plan = new ArrayList<>(map.entrySet());
		current = i;
		done = 0;
	}

	private static void put(Map<BlockPos, BlockState> map, int x, int y, int z, Block b) {
		map.put(new BlockPos(x, y, z), b.getDefaultState());
	}

	private static void chest(Map<BlockPos, BlockState> map, int x, int y, int z) {
		put(map, x, y, z, Blocks.CHEST);
		CHESTS.add(new BlockPos(x, y, z));
	}

	private static void disc(Map<BlockPos, BlockState> map, int x, int y, int z, int radius, Block b) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz <= radius * radius + radius / 2) put(map, x + dx, y, z + dz, b);
			}
		}
	}

	/** Древо мира хранится готовым файлом: строки «x y z код». Сначала стираем старое древо. */
	private static void worldTree(Map<BlockPos, BlockState> map, int x, int y, int z) {
		for (int h = 0; h <= 56; h++) {
			for (int dx = -24; dx <= 24; dx++) {
				for (int dz = -24; dz <= 24; dz++) put(map, x + dx, y + h, z + dz, Blocks.AIR);
			}
		}
		BlockState leaves = Blocks.CHERRY_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
		BlockState azalea = Blocks.FLOWERING_AZALEA_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
		try (java.io.InputStream in = Landmarks.class.getResourceAsStream("/data/arcanum/structures/world_tree.txt")) {
			if (in == null) return;
			java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null) {
				String[] p = line.split(" ");
				if (p.length < 4) continue;
				int px = x + Integer.parseInt(p[0]), py = y + Integer.parseInt(p[1]), pz = z + Integer.parseInt(p[2]);
				switch (p[3]) {
					case "W" -> put(map, px, py, pz, Blocks.DARK_OAK_WOOD);
					case "L" -> map.put(new BlockPos(px, py, pz), leaves);
					case "A" -> map.put(new BlockPos(px, py, pz), azalea);
					case "S" -> put(map, px, py, pz, Blocks.SHROOMLIGHT);
					case "G" -> put(map, px, py, pz, Blocks.PURPLE_STAINED_GLASS);
					case "C" -> chest(map, px, py, pz);
					default -> put(map, px, py, pz, Blocks.AIR);
				}
			}
		} catch (java.io.IOException | NumberFormatException e) {
			// без файла дерево просто не появится
		}
	}

	// ---------- Древо мира (прежняя версия, больше не используется) ----------
	private static void tree(Map<BlockPos, BlockState> map, Random r, int x, int y, int z) {
		for (int h = -4; h < 40; h++) {
			disc(map, x, y + h, z, h < 6 ? 6 : h < 25 ? 4 : 3, Blocks.DARK_OAK_WOOD);
		}
		// корни
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4;
			for (int s = 5; s < 17; s++) {
				int px = x + (int) Math.round(Math.cos(a) * s), pz = z + (int) Math.round(Math.sin(a) * s);
				for (int h = -4; h <= Math.max(0, (16 - s) / 2); h++) put(map, px, y + h, pz, Blocks.DARK_OAK_WOOD);
			}
		}
		// крона и свисающие светящиеся нити
		BlockState leaves = Blocks.CHERRY_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
		int cy = y + 42;
		for (int dx = -22; dx <= 22; dx++) {
			for (int dy = -8; dy <= 11; dy++) {
				for (int dz = -22; dz <= 22; dz++) {
					double d = (dx * dx + dz * dz) / 480.0 + dy * dy / (dy < 0 ? 64.0 : 121.0);
					if (d > 1 || d < 0.45) continue;
					int pick = r.nextInt(20);
					if (pick < 4) put(map, x + dx, cy + dy, z + dz, Blocks.PURPLE_STAINED_GLASS);
					else if (pick == 4) put(map, x + dx, cy + dy, z + dz, Blocks.SHROOMLIGHT);
					else map.put(new BlockPos(x + dx, cy + dy, z + dz), leaves);
				}
			}
		}
		for (int k = 0; k < 90; k++) {
			int dx = r.nextInt(37) - 18, dz = r.nextInt(37) - 18;
			if (dx * dx + dz * dz > 340 || dx * dx + dz * dz < 40) continue;
			int length = 4 + r.nextInt(12);
			for (int h = 0; h < length; h++) put(map, x + dx, cy - 5 - h, z + dz, Blocks.PURPLE_STAINED_GLASS);
			put(map, x + dx, cy - 5 - length, z + dz, Blocks.SHROOMLIGHT);
		}
		// дупло с сокровищем, вход с юга
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 7; dz++) {
				if (Math.abs(dx) == 2 && dz < 3) continue;
				for (int h = 1; h <= 3; h++) put(map, x + dx, y + h, z + dz, Blocks.AIR);
			}
		}
		put(map, x - 2, y, z, Blocks.SHROOMLIGHT);
		put(map, x + 2, y, z, Blocks.SHROOMLIGHT);
		chest(map, x, y + 1, z - 2);
	}

	// ---------- Парящие острова ----------
	private static void islands(ServerWorld w, Map<BlockPos, BlockState> map, Random r, int x, int y, int z) {
		int[][] spots = {{0, 0, 13}, {34, 6, 8}, {-30, 16, 9}, {8, -36, 7}, {-6, 36, 8}};
		for (int[] s : spots) {
			// мост от главного острова
			int steps = Math.max(Math.abs(s[0]), Math.abs(s[1]));
			for (int i = 0; i <= steps && steps > 0; i++) {
				int bx = x + s[0] * i / steps, bz = z + s[1] * i / steps;
				put(map, bx, y, bz, Blocks.SPRUCE_PLANKS);
				put(map, bx + 1, y, bz, Blocks.SPRUCE_PLANKS);
				put(map, bx, y, bz + 1, Blocks.SPRUCE_PLANKS);
			}
		}
		for (int[] s : spots) {
			int ix = x + s[0], iz = z + s[1], radius = s[2];
			disc(map, ix, y, iz, radius, Blocks.GRASS_BLOCK);
			disc(map, ix, y - 1, iz, radius - 1, Blocks.DIRT);
			for (int d = 2; radius - d >= 0; d++) {
				disc(map, ix, y - d, iz, radius - d, d > 5 ? Blocks.DEEPSLATE : Blocks.STONE);
			}
			for (int h = 1; h <= 4; h++) put(map, ix, y - radius - h, iz, Blocks.AMETHYST_BLOCK);
			chest(map, ix + 2, y + 1, iz);
			for (int k = 0; k < 4; k++) {
				double a = k * Math.PI / 2 + 0.8;
				int px = ix + (int) (Math.cos(a) * (radius - 3)), pz = iz + (int) (Math.sin(a) * (radius - 3));
				int height = 2 + r.nextInt(4);
				for (int h = 1; h <= height; h++) put(map, px, y + h, pz, Blocks.AMETHYST_BLOCK);
				put(map, px, y + height + 1, pz, Blocks.END_ROD);
			}
		}
		// древняя колонна с лестницей от земли до главного острова
		int lx = x - 4, lz = z;
		w.getChunk(lx >> 4, lz >> 4);
		int ground = Math.min(y - 20, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, lx, lz));
		for (int h = ground - 6; h <= y; h++) {
			put(map, lx, h, lz + 1, Blocks.STONE_BRICKS);
			put(map, lx, h, lz, Blocks.LADDER);
		}
		put(map, lx, y + 1, lz, Blocks.AIR);
	}

	// ---------- Цитадель демонов ----------
	private static void citadel(Map<BlockPos, BlockState> map, Random r, int x, int y, int z) {
		int half = 17;
		for (int dx = -half; dx <= half; dx++) {
			for (int dz = -half; dz <= half; dz++) {
				for (int h = -8; h < 0; h++) put(map, x + dx, y + h, z + dz, Blocks.BLACKSTONE);
				put(map, x + dx, y - 1, z + dz, r.nextInt(9) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE);
				for (int h = 0; h < 14; h++) put(map, x + dx, y + h, z + dz, Blocks.AIR);
				boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
				boolean gate = dz == half && Math.abs(dx) <= 2;
				if (!edge) continue;
				int top = 7 + ((dx + dz) & 1);
				for (int h = gate ? 5 : 0; h < top; h++) {
					put(map, x + dx, y + h, z + dz, h == 4 ? Blocks.RED_NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
				}
			}
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) spire(map, x + sx * half, y, z + sz * half, 4, 20);
		}
		// главная башня за спиной стража
		spire(map, x, y, z - 10, 6, 34);
		for (int k = 0; k < 12; k++) {
			int px = x + (k % 2 == 0 ? -8 : 8), pz = z + 12 - (k / 2) * 4;
			for (int h = 0; h < 3; h++) put(map, px, y + h, pz, Blocks.POLISHED_BLACKSTONE_BRICKS);
			put(map, px, y + 3, pz, Blocks.SHROOMLIGHT);
		}
		chest(map, x - 1, y, z - 3);
		chest(map, x + 1, y, z - 3);
	}

	/** Сплошная тёмная башня с огненными окнами и двумя рогами. */
	private static void spire(Map<BlockPos, BlockState> map, int x, int y, int z, int radius, int height) {
		for (int h = 0; h < height; h++) {
			disc(map, x, y + h, z, radius, h % 7 == 5 ? Blocks.RED_NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
			if (h % 7 == 2 || h % 7 == 3) put(map, x, y + h, z + radius, Blocks.SHROOMLIGHT);
		}
		for (int h = 0; h < radius + 5; h++) {
			int out = radius - 1 + (h < radius ? h / 2 : radius / 2 - (h - radius) / 2);
			put(map, x - out, y + height + h, z, Blocks.RED_NETHER_BRICKS);
			put(map, x + out, y + height + h, z, Blocks.RED_NETHER_BRICKS);
		}
	}

	// ---------- завершение ----------
	private static void finish(ServerWorld w, WorldState st) {
		Random r = w.random;
		for (BlockPos pos : CHESTS) {
			if (!(w.getBlockEntity(pos) instanceof ChestBlockEntity chest)) continue;
			chest.setStack(4, new ItemStack(ModItems.POUCH_MEDIUM, 1 + r.nextInt(2)));
			chest.setStack(13, Relics.random(r));
			if (current == 2) chest.setStack(22, new ItemStack(ModGear.SWORDS[2 + r.nextInt(3)]));
			chest.setStack(11, com.arcanum.gear.Affixes.randomSword(r));
			chest.markDirty();
		}
		if (current == 2) guard(w, POS[2][0], w.getBlockState(CHESTS.get(0)).isOf(Blocks.CHEST) ? CHESTS.get(0).getY() : 80, POS[2][1]);
		st.add(doneKey(current));
		for (ServerPlayerEntity p : w.getPlayers()) {
			p.sendMessage(Text.literal("[Система] Открыто чудо света: " + NAME[current] + " (X " + POS[current][0] + ", Z " + POS[current][1] + ")")
					.formatted(Formatting.LIGHT_PURPLE), false);
		}
		plan = null;
		current = -1;
	}

	private static void guard(ServerWorld w, int x, int y, int z) {
		var type = ModEntities.MOB_TYPES.get("dark_knight");
		if (type == null) return;
		DungeonMob boss = type.create(w);
		if (boss == null) return;
		boss.refreshPositionAndAngles(x + 0.5, y, z + 4.5, 0, 0);
		boss.initialize(w, w.getLocalDifficulty(boss.getBlockPos()), SpawnReason.STRUCTURE, null);
		boss.scaleToFloor(40);
		boss.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(900);
		boss.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(16);
		boss.getAttributeInstance(EntityAttributes.GENERIC_SCALE).setBaseValue(1.8);
		boss.setHealth(boss.getMaxHealth());
		boss.setCustomName(Text.literal("Владыка цитадели").formatted(Formatting.DARK_RED));
		boss.setCustomNameVisible(true);
		boss.setPersistent();
		boss.addCommandTag(BossAttacks.CHAMPION);
		w.spawnEntity(boss);
	}
}
