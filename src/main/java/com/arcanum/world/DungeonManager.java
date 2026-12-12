package com.arcanum.world;

import com.arcanum.Arcanum;
import com.arcanum.ModBlocks;
import com.arcanum.ModEntities;
import com.arcanum.ModGear;
import com.arcanum.ModItems;
import com.arcanum.magic.MagicManager;
import com.arcanum.magic.PlayerMagic;
import com.arcanum.magic.Quests;
import com.arcanum.mob.DungeonBossEntity;
import com.arcanum.mob.DungeonMob;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Подземелья: у каждого из 7 городов своё, по 100 этажей. Этаж (d, f) строится при первом входе:
 * 9 комнат 3×3, коридоры, монстры, на каждом этаже босс, сундуки каждые 5 этажей.
 * Все этажи лежат в измерении arcanum:dungeon: этаж f — со сдвигом f*512 по X, подземелье d — d*512 по Z.
 */
public final class DungeonManager {
	public static final int PITCH = 512, ROOM = 16, STEP = 28, FLOOR_Y = 63;
	public static final RegistryKey<net.minecraft.world.World> KEY = RegistryKey.of(RegistryKeys.WORLD, Arcanum.id("dungeon"));
	private static final int FL = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

	private DungeonManager() {}

	/** Расположение комнат этажа. */
	private record Layout(int ox, int oz, int si, int sj, int bi, int bj, boolean chests) {
		static Layout of(int d, int f) {
			Random r = new Random((d + 1) * 100003L + f * 7919L);
			int corner = r.nextInt(4);
			int si = (corner & 1) == 0 ? 0 : 2, sj = (corner & 2) == 0 ? 0 : 2;
			return new Layout(f * PITCH, d * PITCH, si, sj, 2 - si, 2 - sj, f % 5 == 0);
		}
		int cx(int i) { return ox + 6 + i * STEP + ROOM / 2; }
		int cz(int j) { return oz + 6 + j * STEP + ROOM / 2; }
	}

	private static BlockState wallOf(int d, int salt) {
		Block[][] sets = {
				{Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS},
				{Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES},
				{Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE},
				{Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE},
				{Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS},
				{Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE},
				{Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS}};
		Block[] s = sets[Math.floorMod(d, sets.length)];
		return s[Math.floorMod(salt, s.length)].getDefaultState();
	}

	private static void set(ServerWorld w, int x, int y, int z, BlockState s) {
		w.setBlockState(new BlockPos(x, y, z), s, FL);
	}

	private static void shell(ServerWorld w, int d, int x1, int z1, int x2, int z2, int h) {
		// пол и потолок
		Random r = new Random(x1 * 31L + z1);
		for (int x = x1 - 1; x <= x2 + 1; x++) {
			for (int z = z1 - 1; z <= z2 + 1; z++) {
				set(w, x, FLOOR_Y, z, wallOf(d, r.nextInt(3)));
				set(w, x, FLOOR_Y + h + 1, z, wallOf(d, r.nextInt(3)));
			}
		}
		for (int y = FLOOR_Y + 1; y <= FLOOR_Y + h; y++) {
			for (int x = x1 - 1; x <= x2 + 1; x++) {
				set(w, x, y, z1 - 1, wallOf(d, r.nextInt(3)));
				set(w, x, y, z2 + 1, wallOf(d, r.nextInt(3)));
			}
			for (int z = z1; z <= z2; z++) {
				set(w, x1 - 1, y, z, wallOf(d, r.nextInt(3)));
				set(w, x2 + 1, y, z, wallOf(d, r.nextInt(3)));
			}
		}
	}

	private static void lights(ServerWorld w, int x1, int z1, int x2, int z2, int h) {
		for (int x = x1 + 2; x <= x2; x += 6) for (int z = z1 + 2; z <= z2; z += 6) set(w, x, FLOOR_Y + h + 1, z, Blocks.GLOWSTONE.getDefaultState());
	}

	public static void buildFloor(ServerWorld w, int d, int f) {
		MinecraftServer server = w.getServer();
		WorldState st = WorldState.get(server);
		String flag = "floor" + d + "_" + f;
		if (st.has(flag)) return;
		st.add(flag);
		Layout L = Layout.of(d, f);
		Random r = new Random(L.ox * 31L + L.oz + 17);

		// комнаты
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				int rx = L.ox + 6 + i * STEP, rz = L.oz + 6 + j * STEP;
				boolean boss = i == L.bi && j == L.bj;
				int h = boss ? 16 : 7;
				shell(w, d, rx, rz, rx + ROOM - 1, rz + ROOM - 1, h);
				lights(w, rx, rz, rx + ROOM - 1, rz + ROOM - 1, h);
				// колонны по углам
				for (int[] c : new int[][]{{2, 2}, {13, 2}, {2, 13}, {13, 13}}) {
					for (int y = 1; y <= h; y++) set(w, rx + c[0], FLOOR_Y + y, rz + c[1], Blocks.POLISHED_ANDESITE.getDefaultState());
				}
			}
		}
		// коридоры: восток-запад и север-юг (5 шириной, 5 высотой)
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				int rx = L.ox + 6 + i * STEP, rz = L.oz + 6 + j * STEP;
				if (i < 2) corridor(w, d, rx + ROOM + 1, rz + 6, rx + STEP - 2, rz + 10, true);
				if (j < 2) corridor(w, d, rx + 6, rz + ROOM + 1, rx + 10, rz + STEP - 2, false);
			}
		}
		// проёмы в стенах комнат
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				int rx = L.ox + 6 + i * STEP, rz = L.oz + 6 + j * STEP;
				for (int y = 1; y <= 5; y++) {
					for (int k = 6; k <= 10; k++) {
						if (i < 2) { set(w, rx + ROOM, FLOOR_Y + y, rz + k, Blocks.AIR.getDefaultState()); set(w, rx + STEP - 1, FLOOR_Y + y, rz + k, Blocks.AIR.getDefaultState()); }
						if (j < 2) { set(w, rx + k, FLOOR_Y + y, rz + ROOM, Blocks.AIR.getDefaultState()); set(w, rx + k, FLOOR_Y + y, rz + STEP - 1, Blocks.AIR.getDefaultState()); }
					}
				}
			}
		}
		bossDoor(w, L, true);
		// подъём в стартовой комнате
		int sx = L.cx(L.si), sz = L.cz(L.sj);
		set(w, sx, FLOOR_Y + 1, sz, ModBlocks.DUNGEON_UP.getDefaultState());
		for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
			set(w, sx + o[0], FLOOR_Y + 1, sz + o[1], Blocks.CHISELED_STONE_BRICKS.getDefaultState());
			set(w, sx + o[0], FLOOR_Y + 2, sz + o[1], Blocks.LANTERN.getDefaultState());
		}
		// монстры в остальных комнатах
		List<String> pool = pool(f);
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				if ((i == L.si && j == L.sj) || (i == L.bi && j == L.bj)) continue;
				if (L.chests && i == 1 && j == 1) continue;
				int n = Math.min(8, 3 + f / 20 + r.nextInt(2));
				for (int k = 0; k < n; k++) {
					double x = L.cx(i) + r.nextInt(11) - 5, z = L.cz(j) + r.nextInt(11) - 5;
					spawnMob(w, pool.get(r.nextInt(pool.size())), x + 0.5, FLOOR_Y + 1, z + 0.5, f);
				}
			}
		}
		// сундуки каждые 5 этажей
		if (L.chests) {
			int cx = L.cx(1), cz = L.cz(1);
			int chests = f % 25 == 0 ? 3 : 2;
			for (int c = 0; c < chests; c++) {
				BlockPos p = new BlockPos(cx - 2 + c * 2, FLOOR_Y + 1, cz);
				w.setBlockState(p, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH), FL);
				BlockEntity be = w.getBlockEntity(p);
				if (be instanceof ChestBlockEntity ch) fillChest(ch, f, r);
				set(w, p.getX(), FLOOR_Y + 2, p.getZ() + 2, Blocks.LANTERN.getDefaultState());
			}
		}
		// босс
		DungeonBossEntity boss = ModEntities.BOSS_TYPES.get(ModEntities.bossKind(d, f)).create(w);
		if (boss != null) {
			boss.refreshPositionAndAngles(L.cx(L.bi) + 0.5, FLOOR_Y + 1, L.cz(L.bj) + 0.5, 0, 0);
			boss.setup(d, f);
			w.spawnEntity(boss);
		}
	}

	/** Железные двери в проёмах комнаты босса: закрыты, пока этаж не зачищен. */
	private static void bossDoor(ServerWorld w, Layout L, boolean close) {
		int rx = L.ox + 6 + L.bi * STEP, rz = L.oz + 6 + L.bj * STEP;
		net.minecraft.block.BlockState st = close ? Blocks.IRON_BLOCK.getDefaultState() : Blocks.AIR.getDefaultState();
		for (int y = 1; y <= 5; y++) {
			for (int k = 6; k <= 10; k++) {
				if (L.bi < 2) set(w, rx + ROOM, FLOOR_Y + y, rz + k, st);
				if (L.bi > 0) set(w, rx - 1, FLOOR_Y + y, rz + k, st);
				if (L.bj < 2) set(w, rx + k, FLOOR_Y + y, rz + ROOM, st);
				if (L.bj > 0) set(w, rx + k, FLOOR_Y + y, rz - 1, st);
			}
		}
	}

	/** Этаж зачищен — двери в комнату босса открываются. */
	public static void openBossDoors(ServerWorld w, int d, int f) {
		Layout L = Layout.of(d, f);
		bossDoor(w, L, false);
		int bx = L.cx(L.bi), bz = L.cz(L.bj);
		for (ServerPlayerEntity p : w.getPlayers(pl -> pl.squaredDistanceTo(bx, FLOOR_Y, bz) < 110 * 110)) {
			p.sendMessage(Text.literal("Этаж зачищен — двери в зал стража открылись!").formatted(Formatting.GREEN), false);
			w.playSound(null, p.getBlockPos(), net.minecraft.sound.SoundEvents.BLOCK_IRON_DOOR_OPEN, net.minecraft.sound.SoundCategory.BLOCKS, 1.2f, 0.6f);
		}
	}

	private static void corridor(ServerWorld w, int d, int x1, int z1, int x2, int z2, boolean alongX) {
		Random r = new Random(x1 * 17L + z1);
		for (int x = x1 - (alongX ? 0 : 1); x <= x2 + (alongX ? 0 : 1); x++) {
			for (int z = z1 - (alongX ? 1 : 0); z <= z2 + (alongX ? 1 : 0); z++) {
				boolean inside = x >= x1 && x <= x2 && z >= z1 && z <= z2;
				set(w, x, FLOOR_Y, z, wallOf(d, r.nextInt(3)));
				set(w, x, FLOOR_Y + 6, z, wallOf(d, r.nextInt(3)));
				if (!inside) for (int y = 1; y <= 5; y++) set(w, x, FLOOR_Y + y, z, wallOf(d, r.nextInt(3)));
			}
		}
		set(w, (x1 + x2) / 2, FLOOR_Y + 6, (z1 + z2) / 2, Blocks.GLOWSTONE.getDefaultState());
	}

	/** Порядок монстров по силе: на этаже живёт ровно один вид, чем глубже — тем сильнее. */
	private static final String[] MOB_ORDER = {"goblin", "bandit", "ghoul", "gel_slime", "hellhound", "tarantula", "skeleton_knight", "cultist",
			"orc", "werewolf", "necromancer", "minotaur", "shadow_assassin", "dark_knight", "ice_giant", "golem_guardian", "cyclops"};

	private static List<String> pool(int f) {
		int i = Math.max(0, Math.min(MOB_ORDER.length - 1, (f - 1) * MOB_ORDER.length / 100));
		return List.of(MOB_ORDER[i]);
	}

	private static void spawnMob(ServerWorld w, String id, double x, double y, double z, int f) {
		if (id.equals("tarantula") || id.equals("gel_slime")) {
			net.minecraft.entity.mob.MobEntity e = id.equals("tarantula") ? ModEntities.TARANTULA.create(w) : ModEntities.SLIME.create(w);
			if (e == null) return;
			e.refreshPositionAndAngles(x, y, z, w.random.nextFloat() * 360f, 0);
			e.initialize(w, w.getLocalDifficulty(e.getBlockPos()), SpawnReason.STRUCTURE, null);
			e.setPersistent();
			w.spawnEntity(e);
			return;
		}
		EntityType<DungeonMob> t = ModEntities.MOB_TYPES.get(id);
		if (t == null) return;
		DungeonMob m = t.create(w);
		if (m == null) return;
		m.refreshPositionAndAngles(x, y, z, w.random.nextFloat() * 360f, 0);
		m.initialize(w, w.getLocalDifficulty(m.getBlockPos()), SpawnReason.STRUCTURE, null);
		m.scaleToFloor(f);
		m.setPersistent();
		w.spawnEntity(m);
	}

	private static void fillChest(ChestBlockEntity ch, int f, Random r) {
		List<ItemStack> loot = new ArrayList<>();
		loot.add(new ItemStack(ModItems.POUCH_SMALL, 1 + f / 10));
		if (f >= 20) loot.add(new ItemStack(ModItems.POUCH_MEDIUM, 1 + f / 30));
		if (f >= 50) loot.add(new ItemStack(ModItems.POUCH_LARGE, 1 + f / 50));
		loot.add(new ItemStack(ModItems.SMALL_MAGESTONE, 2 + r.nextInt(5)));
		if (f >= 10) loot.add(new ItemStack(ModItems.MEDIUM_MAGESTONE, 1 + r.nextInt(3)));
		if (f >= 30) loot.add(new ItemStack(ModItems.LARGE_MAGESTONE, 1 + r.nextInt(2)));
		loot.add(new ItemStack(ModItems.ELIXIR_MEDIUM, 1 + r.nextInt(3)));
		loot.add(new ItemStack(Items.DIAMOND, 1 + f / 10));
		loot.add(new ItemStack(Items.GOLDEN_APPLE, 1 + r.nextInt(3)));
		loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 8 + r.nextInt(16)));
		int set = f < 25 ? 0 : f < 60 ? 1 : 2;
		loot.add(new ItemStack(ModGear.ARMOR[set][r.nextInt(4)]));
		loot.add(new ItemStack(ModGear.SWORDS[Math.min(4, f / 20)]));
		if (f >= 30) loot.add(new ItemStack(ModItems.STAFFS[Math.min(5, f / 20)]));
		int[] slots = new int[27];
		for (int i = 0; i < 27; i++) slots[i] = i;
		for (int i = 26; i > 0; i--) { int j = r.nextInt(i + 1); int t = slots[i]; slots[i] = slots[j]; slots[j] = t; }
		for (int i = 0; i < loot.size() && i < 27; i++) ch.setStack(slots[i], loot.get(i));
	}

	// ---------- вход, выход, переходы ----------
	public static int floorOf(int x) { return Math.floorDiv(x, PITCH); }
	public static int dungeonOf(int z) { return Math.floorDiv(z, PITCH); }

	public static void usePortal(ServerPlayerEntity p, DungeonPortalBlock.Mode mode, BlockPos pos) {
		MinecraftServer server = p.getServer();
		switch (mode) {
			case GATE -> {
				int best = -1; double bd = 40 * 40;
				for (int i = 0; i < Cities.COUNT; i++) {
					double dx = Cities.GATE[i][0] - pos.getX(), dz = Cities.GATE[i][1] - pos.getZ();
					if (dx * dx + dz * dz < bd) { bd = dx * dx + dz * dz; best = i; }
				}
				if (best < 0) { p.sendMessage(Text.literal("Врата молчат..."), true); return; }
				enter(p, best, 1);
			}
			case DOWN -> {
				int f = floorOf(pos.getX()), d = dungeonOf(pos.getZ());
				if (f >= 100) { p.sendMessage(Text.literal("Глубже пути нет — вы покорили подземелье!").formatted(Formatting.GOLD), true); return; }
				enter(p, d, f + 1);
			}
			case UP -> {
				int f = floorOf(pos.getX()), d = dungeonOf(pos.getZ());
				if (f <= 1) {
					ServerWorld ow = server.getOverworld();
					int gx = Cities.GATE[d][0], gz = Cities.GATE[d][1];
					ow.getChunk(gx >> 4, gz >> 4);
					ow.getChunk(gx >> 4, (gz + 18) >> 4);
					int y = ow.getTopY(Heightmap.Type.MOTION_BLOCKING, gx, gz + 18);
					p.teleport(ow, gx + 0.5, y, gz + 18.5, 0, 0);
				} else {
					ServerWorld dw = server.getWorld(KEY);
					Layout L = Layout.of(d, f - 1);
					p.teleport(dw, L.cx(L.bi) + 0.5, FLOOR_Y + 1, L.cz(L.bj) + 2.5, p.getYaw(), 0);
					p.sendMessage(Text.literal("Этаж " + (f - 1)).formatted(Formatting.GRAY), true);
				}
			}
		}
	}

	public static void enter(ServerPlayerEntity p, int d, int f) {
		MinecraftServer server = p.getServer();
		ServerWorld dw = server.getWorld(KEY);
		if (dw == null) { p.sendMessage(Text.literal("Измерение подземелья недоступно").formatted(Formatting.RED), false); return; }
		p.sendMessage(Text.literal("Этаж " + f + " строится, подождите...").formatted(Formatting.GRAY), true);
		buildFloor(dw, d, f);
		Layout L = Layout.of(d, f);
		p.teleport(dw, L.cx(L.si) + 0.5, FLOOR_Y + 1, L.cz(L.sj) + 2.5, 0, 0);
		PlayerMagic m = MagicManager.data(p);
		if (f > m.best[d]) m.best[d] = f;
		Quests.onFloor(p, m, f);
		MagicManager.markDirty(p);
		MagicManager.sync(p);
		p.sendMessage(Text.literal(Cities.DUNGEON[d] + " — этаж " + f).formatted(Formatting.GOLD), true);
	}

	public static void onBossKilled(ServerWorld w, DungeonBossEntity boss, int d, int f) {
		if (w.getRegistryKey() != KEY) return;
		WorldState st = WorldState.get(w.getServer());
		Layout L = Layout.of(d, f);
		int bx = L.cx(L.bi), bz = L.cz(L.bj);
		if (f < 100) {
			set(w, bx, FLOOR_Y + 1, bz, ModBlocks.DUNGEON_DOWN.getDefaultState());
			Tasks_buildNext(w, d, f + 1);
		}
		for (ServerPlayerEntity p : w.getPlayers(pl -> pl.squaredDistanceTo(boss) < 70 * 70)) {
			PlayerMagic m = MagicManager.data(p);
			int gold = 40 * f, pts = 2 * f + (f % 10 == 0 ? 20 : 0);
			if (f == 100) { gold += 20000; pts += 500; }
			m.gold += gold;
			m.points += pts;
			if (f > m.best[d]) m.best[d] = f;
			Quests.onFloor(p, m, f);
			MagicManager.markDirty(p);
			MagicManager.sync(p);
			p.sendMessage(Text.literal("Страж этажа " + f + " повержен! +" + gold + " золота, +" + pts + " очк.").formatted(Formatting.GOLD), false);
			if (f < 100) p.sendMessage(Text.literal("В центре зала открылся спуск вниз.").formatted(Formatting.GREEN), false);
		}
		bossDoor(w, L, false);
		st.add("boss" + d + "_" + f);
	}

	/** Заранее строим следующий этаж, чтобы спуск не подвисал. */
	private static void Tasks_buildNext(ServerWorld w, int d, int f) {
		com.arcanum.magic.Tasks.later(40, () -> buildFloor(w, d, f));
	}
}
