package com.arcanum.world;

import com.arcanum.ModBlocks;
import com.arcanum.ModEntities;
import com.arcanum.ModGear;
import com.arcanum.ModItems;
import com.arcanum.magic.MagicManager;
import com.arcanum.magic.PlayerMagic;
import com.arcanum.mob.DungeonMob;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Башня испытаний: 50 этажей к северу от первой столицы, каждый пятый этаж — чемпион. */
public final class Tower {
	public static final int X = Cities.CITY[0][0], Z = Cities.CITY[0][1] - 240;
	private static final int FLOORS = 50, HALF = 10, STEP = 5, BASE = 40;
	/** Ширина яруса и радиус угловых башенок по пяти зонам: башня сужается к вершине. */
	private static final int[] W = {22, 18, 15, 13, 11};
	private static final double[] RT = {5.2, 4.6, 4.2, 4.0, 3.8};
	private static final int ENTRY_Z = Z + W[0] + 5;

	private static final Block[] INT = {Blocks.MOSSY_STONE_BRICKS, Blocks.CUT_SANDSTONE, Blocks.PRISMARINE_BRICKS,
			Blocks.NETHER_BRICKS, Blocks.PURPUR_BLOCK};
	private static final Block[][] EXT = {
			{Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE},
			{Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE_BRICKS},
			{Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE},
			{Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS},
			{Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE}};
	private static final Block[] ROOF = {Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES};
	private static final Block[] PIL = {Blocks.STRIPPED_DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_BLACKSTONE, Blocks.CHISELED_DEEPSLATE};

	private static final String[] ZONE = {"Заросшие залы", "Песчаные гробницы", "Затонувшие палаты", "Адская кузня", "Звёздный предел"};
	private static final String[][] MOBS = {{"goblin", "bandit"}, {"ghoul", "skeleton_knight"}, {"orc", "cultist"},
			{"werewolf", "necromancer"}, {"dark_knight", "shadow_assassin"}};
	private static final String[] CHAMPIONS = {"orc", "skeleton_knight", "golem_guardian", "minotaur", "necromancer",
			"werewolf", "cyclops", "ice_giant", "shadow_assassin", "dark_knight"};

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Tower::tick);
	}

	private static int floorY(int n) { return BASE + (n - 1) * STEP; }

	/** Шагов стройки: 3 порции фундамента, 50 этажей, вход. */
	private static final int STEPS = 54;

	private static void tick(MinecraftServer server) {
		ServerWorld ow = server.getOverworld();
		if (!ContinentGenerator.isContinent(ow)) return;
		WorldState st = WorldState.get(server);
		if (st.has("tw2_done")) return;
		boolean near = false;
		for (ServerPlayerEntity p : ow.getPlayers()) {
			double dx = p.getX() - X, dz = p.getZ() - Z;
			if (dx * dx + dz * dz < 450 * 450) near = true;
		}
		if (!near) return;
		for (int s = 0; s < STEPS; s++) {
			if (st.has("tw2_s" + s)) continue;
			if (s < 3) foundation(ow, st, s);
			else if (s < 53) buildFloor(ow, s - 2);
			else entrance(ow);
			st.add("tw2_s" + s);
			return;
		}
		st.add("tw2_done");
		for (ServerPlayerEntity p : ow.getPlayers()) {
			p.sendMessage(Text.literal("[Система] К северу от столицы поднялась Башня испытаний: X " + X + ", Z " + Z)
					.formatted(Formatting.LIGHT_PURPLE), false);
		}
	}

	private static void set(ServerWorld w, int x, int y, int z, Block b) {
		w.setBlockState(new BlockPos(x, y, z), b.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	private static boolean sq(int dx, int dz, int w) {
		return Math.max(Math.abs(dx), Math.abs(dz)) <= w && Math.abs(dx) + Math.abs(dz) <= w * 3 / 2;
	}

	private static double turretDist(int dx, int dz, int w) {
		int c = w - 3;
		double best = 99;
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) best = Math.min(best, Math.hypot(dx - sx * c, dz - sz * c));
		}
		return best;
	}

	private static boolean solidAt(int dx, int dz, int w, double r) {
		return sq(dx, dz, w) || turretDist(dx, dz, w) <= r;
	}

	private static int hash(int x, int y, int z) {
		return (x * 73856093 ^ y * 19349663 ^ z * 83492791) & 0xffff;
	}

	/** Фундамент и уборка остатков прежней башни. */
	private static void foundation(ServerWorld w, WorldState st, int part) {
		if (part == 0 && st.has("tower_done")) {
			// прежняя башня: крыша выше новой и старый вход у стены
			for (int dx = -11; dx <= 11; dx++) {
				for (int dz = -11; dz <= 11; dz++) {
					for (int y = floorY(FLOORS) + 6; y < 319; y++) set(w, X + dx, y, Z + dz, Blocks.AIR);
				}
			}
			int ez = Z + 14;
			w.getChunk(X >> 4, ez >> 4);
			int ground = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, X, ez);
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = ez - 4; dz <= ez + 3; dz++) {
					for (int y = ground - 2; y <= ground + 5; y++) set(w, X + dx, y, dz, Blocks.AIR);
				}
			}
		}
		int from = 22 + part * 6, to = from + 6;
		for (int y = from; y < to; y++) {
			for (int dx = -26; dx <= 26; dx++) {
				for (int dz = -26; dz <= 26; dz++) {
					if (solidAt(dx, dz, W[0], RT[0])) set(w, X + dx, y, Z + dz, Blocks.COBBLED_DEEPSLATE);
				}
			}
		}
	}

	/** Один этаж: внутри просторный зал, снаружи крепостная оболочка своего яруса. */
	private static void buildFloor(ServerWorld w, int n) {
		int zone = (n - 1) / 10, wd = W[zone], y = floorY(n);
		double r = RT[zone];
		boolean last = n % 10 == 0;
		int top = wd + 6;
		for (int dx = -top; dx <= top; dx++) {
			for (int dz = -top; dz <= top; dz++) {
				int m = Math.max(Math.abs(dx), Math.abs(dz));
				if (m <= HALF - 1) {
					boolean lamp = Math.floorMod(dx, 6) == 3 && Math.floorMod(dz, 6) == 3;
					set(w, X + dx, y, Z + dz, lamp ? Blocks.SHROOMLIGHT : INT[zone]);
					for (int h = 1; h < STEP; h++) set(w, X + dx, y + h, Z + dz, Blocks.AIR);
					continue;
				}
				if (m == HALF) {
					for (int h = 0; h < STEP; h++) set(w, X + dx, y + h, Z + dz, INT[zone]);
					continue;
				}
				boolean insq = sq(dx, dz, wd);
				double td = turretDist(dx, dz, wd);
				boolean inTurret = td <= r;
				if (insq || inTurret) {
					boolean allIn = solidAt(dx + 2, dz, wd, r) && solidAt(dx - 2, dz, wd, r)
							&& solidAt(dx, dz + 2, wd, r) && solidAt(dx, dz - 2, wd, r);
					boolean shell = !allIn || (inTurret && !insq && td >= r - 1.6);
					for (int h = 0; h < STEP; h++) {
						boolean solid = shell || (last && h == STEP - 1) || m <= HALF + 1;
						if (!solid) continue;
						Block b = EXT[zone][hash(dx, y + h, dz) % 5];
						if (h == 0 && Math.floorMod(dx + dz, 2) == 0) b = PIL[zone];
						int along = Math.abs(dx) == wd ? Math.abs(dz) : Math.abs(dx);
						if ((Math.abs(dx) == wd || Math.abs(dz) == wd) && along % 6 == 3 && (h == 2 || h == 3)
								&& Math.abs(dx) + Math.abs(dz) <= wd * 3 / 2 - 1) b = Blocks.BLACKSTONE;
						set(w, X + dx, y + h, Z + dz, b);
					}
				} else {
					// контрфорсы вдоль стен
					boolean a = (Math.abs(dx) == wd + 1 || Math.abs(dx) == wd + 2) && Math.abs(dz) <= wd - 6
							&& Math.floorMod(dz, 7) == 0 && (Math.abs(dx) == wd + 1 || n % 10 < 5);
					boolean b2 = (Math.abs(dz) == wd + 1 || Math.abs(dz) == wd + 2) && Math.abs(dx) <= wd - 6
							&& Math.floorMod(dx, 7) == 0 && (Math.abs(dz) == wd + 1 || n % 10 < 5);
					if (a || b2) for (int h = 0; h < STEP; h++) set(w, X + dx, y + h, Z + dz, PIL[zone]);
				}
			}
		}
		set(w, X, y + 1, Z, ModBlocks.TRIAL_CORE);
		if (last) roofs(w, zone, y);
	}

	/** Скатная крыша яруса, башенки с конусами и на самом верху шпиль с кристаллом. */
	private static void roofs(ServerWorld w, int zone, int y) {
		int wd = W[zone];
		if (zone < 4) {
			int wn = W[zone + 1], rh = 7;
			for (int t = 0; t < rh; t++) {
				int ww = wd + 1 - (int) ((t + 1) * (wd + 1 - wn) / (double) rh);
				for (int dx = -ww - 1; dx <= ww + 1; dx++) {
					for (int dz = -ww - 1; dz <= ww + 1; dz++) {
						if (!sq(dx, dz, ww)) continue;
						boolean edge = !(sq(dx + 1, dz, ww) && sq(dx - 1, dz, ww) && sq(dx, dz + 1, ww) && sq(dx, dz - 1, ww));
						if (edge || t == 0 || t == rh - 1) set(w, X + dx, y + 5 + t, Z + dz, ROOF[zone]);
					}
				}
			}
			for (int dx = -wd - 1; dx <= wd + 1; dx++) {
				for (int dz = -wd - 1; dz <= wd + 1; dz++) {
					if (sq(dx, dz, wd) && !sq(dx, dz, wd - 1) && Math.floorMod(dx + dz, 2) == 0) set(w, X + dx, y + 5, Z + dz, EXT[zone][0]);
				}
			}
		}
		int c = wd - 3;
		double r = RT[zone];
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				for (int t = 0; t < 12; t++) {
					double rr = (r + 0.6) * (1 - t / 12.0) + 0.3;
					int ri = (int) Math.ceil(rr);
					for (int ddx = -ri; ddx <= ri; ddx++) {
						for (int ddz = -ri; ddz <= ri; ddz++) {
							double d = Math.hypot(ddx, ddz);
							if (d <= rr && (t == 0 || d >= rr - 1.2 || t >= 8)) set(w, X + sx * c + ddx, y + 5 + t, Z + sz * c + ddz, ROOF[zone]);
						}
					}
				}
				set(w, X + sx * c, y + 17, Z + sz * c, Blocks.END_ROD);
			}
		}
		if (zone == 4) {
			double big = wd + 1;
			for (int t = 0; t < 22; t++) {
				double rr = big * (1 - t / 22.0);
				int ri = (int) Math.ceil(rr);
				for (int ddx = -ri; ddx <= ri; ddx++) {
					for (int ddz = -ri; ddz <= ri; ddz++) {
						double d = Math.hypot(ddx, ddz);
						if (d <= rr && (t < 2 || d >= rr - 1.5 || t > 14)) set(w, X + ddx, y + 5 + t, Z + ddz, t % 7 == 6 ? Blocks.AMETHYST_BLOCK : ROOF[zone]);
					}
				}
			}
			for (int t = 22; t < 29; t++) set(w, X, y + 5 + t, Z, t < 27 ? Blocks.AMETHYST_BLOCK : t == 27 ? Blocks.END_ROD : Blocks.SEA_LANTERN);
		}
	}

	/** Площадка со входом перед южной стеной. */
	private static void entrance(ServerWorld w) {
		w.getChunk(X >> 4, ENTRY_Z >> 4);
		int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, X, ENTRY_Z);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				set(w, X + dx, y - 1, ENTRY_Z + dz, Blocks.POLISHED_DEEPSLATE);
				for (int h = 0; h < 4; h++) set(w, X + dx, y + h, ENTRY_Z + dz, Blocks.AIR);
			}
		}
		for (int h = 0; h < 4; h++) {
			set(w, X - 2, y + h, ENTRY_Z - 2, Blocks.CRYING_OBSIDIAN);
			set(w, X + 2, y + h, ENTRY_Z - 2, Blocks.CRYING_OBSIDIAN);
		}
		set(w, X, y, ENTRY_Z - 2, ModBlocks.TRIAL_CORE);
	}

	// ---------- испытания ----------
	private static String flag(String kind, ServerPlayerEntity p, int n) {
		return kind + ":" + p.getUuidAsString() + ":" + n;
	}

	private static int best(WorldState st, ServerPlayerEntity p) {
		int n = 0;
		while (n < FLOORS && st.has(flag("tc", p, n + 1))) n++;
		return n;
	}

	private static void say(ServerPlayerEntity p, String text, Formatting color) {
		p.sendMessage(Text.literal(text).formatted(color), false);
	}

	public static void use(ServerPlayerEntity p, BlockPos pos) {
		ServerWorld w = p.getServerWorld();
		if (w.getRegistryKey() != World.OVERWORLD || Math.abs(pos.getX() - X) > W[0] + 8 || Math.abs(pos.getZ() - Z) > W[0] + 8) return;
		WorldState st = WorldState.get(p.getServer());
		boolean inside = pos.getX() == X && pos.getZ() == Z;
		if (!inside) {
			int next = Math.min(FLOORS, best(st, p) + 1);
			say(p, "[Система] Этаж " + next + " — " + ZONE[(next - 1) / 10] + ". Нажмите на ядро в центре, чтобы начать. Shift+ПКМ по ядру — выход.", Formatting.LIGHT_PURPLE);
			toFloor(p, next);
			return;
		}
		if (p.isSneaking()) { exit(p); return; }
		int n = (pos.getY() - 1 - BASE) / STEP + 1;
		if (n < 1 || n > FLOORS) return;
		if (n > best(st, p) + 1) { say(p, "Сначала пройдите нижние этажи.", Formatting.RED); return; }
		if (st.has(flag("tc", p, n))) {
			if (n < FLOORS) toFloor(p, n + 1);
			else exit(p);
			return;
		}
		String tag = "tower_" + n;
		Box room = new Box(X - HALF, floorY(n), Z - HALF, X + HALF + 1, floorY(n) + STEP, Z + HALF + 1);
		int left = w.getEntitiesByClass(MobEntity.class, room, e -> e.isAlive() && e.getCommandTags().contains(tag)).size();
		if (left > 0) {
			say(p, "Осталось врагов: " + left, Formatting.RED);
		} else if (!st.has(flag("ts", p, n))) {
			if (w.getDifficulty() == Difficulty.PEACEFUL) {
				say(p, "На мирной сложности испытания не начинаются.", Formatting.RED);
				return;
			}
			st.add(flag("ts", p, n));
			start(w, n, tag);
			say(p, "[Система] Испытание этажа " + n + " началось!", Formatting.GOLD);
		} else {
			st.add(flag("tc", p, n));
			reward(p, n);
		}
	}

	private static void toFloor(ServerPlayerEntity p, int n) {
		p.teleport(p.getServerWorld(), X + 0.5, floorY(n) + 1, Z + 3.5, 180, 0);
		p.sendMessage(Text.literal("Этаж " + n + " — " + ZONE[(n - 1) / 10]).formatted(Formatting.GOLD), true);
	}

	private static void exit(ServerPlayerEntity p) {
		ServerWorld w = p.getServerWorld();
		w.getChunk(X >> 4, ENTRY_Z >> 4);
		int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, X, ENTRY_Z + 1);
		p.teleport(w, X + 0.5, y, ENTRY_Z + 1.5, 180, 0);
	}

	private static void start(ServerWorld w, int n, String tag) {
		if (n % 5 == 0) {
			DungeonMob boss = spawn(w, CHAMPIONS[n / 5 - 1], n, tag, 0, -6);
			if (boss == null) return;
			boss.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(100 + 40.0 * n);
			boss.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE).setBaseValue(5 + 0.5 * n);
			boss.setHealth(boss.getMaxHealth());
			boss.setCustomName(Text.literal("Чемпион " + n + "-го этажа").formatted(Formatting.RED));
			boss.setCustomNameVisible(true);
			boss.addCommandTag(com.arcanum.mob.BossAttacks.CHAMPION);
			// крупнее обычных, если помещается под потолком
			var size = boss.getAttributeInstance(EntityAttributes.GENERIC_SCALE);
			if (size != null && boss.getHeight() * 1.25f < 3.9f) size.setBaseValue(1.25);
			return;
		}
		String[] pool = MOBS[(n - 1) / 10];
		int count = Math.min(8, 3 + n / 8);
		for (int i = 0; i < count; i++) {
			double a = Math.PI * 2 * i / count;
			spawn(w, pool[i % pool.length], n, tag, (int) Math.round(Math.cos(a) * 7), (int) Math.round(Math.sin(a) * 7));
		}
	}

	private static DungeonMob spawn(ServerWorld w, String id, int n, String tag, int dx, int dz) {
		var type = ModEntities.MOB_TYPES.get(id);
		if (type == null) return null;
		DungeonMob m = type.create(w);
		if (m == null) return null;
		m.refreshPositionAndAngles(X + dx + 0.5, floorY(n) + 1, Z + dz + 0.5, w.random.nextFloat() * 360f, 0);
		m.initialize(w, w.getLocalDifficulty(m.getBlockPos()), SpawnReason.STRUCTURE, null);
		m.scaleToFloor(n);
		m.setPersistent();
		m.addCommandTag(tag);
		w.spawnEntity(m);
		return m;
	}

	private static void reward(ServerPlayerEntity p, int n) {
		PlayerMagic m = MagicManager.data(p);
		int gold = 30 * n, points = 2 * n;
		if (n % 5 == 0) {
			p.getInventory().offerOrDrop(new ItemStack(ModItems.POUCH_MEDIUM, 1 + n / 20));
			p.getInventory().offerOrDrop(com.arcanum.gear.Relics.random(p.getRandom()));
		}
		if (n % 10 == 0) {
			int tier = n / 10 - 1;
			p.getInventory().offerOrDrop(com.arcanum.gear.Affixes.roll(new ItemStack(ModGear.SWORDS[Math.min(ModGear.SWORDS.length - 1, tier)]), p.getRandom()));
			p.getInventory().offerOrDrop(new ItemStack(ModGear.ARMOR[Math.min(ModGear.ARMOR.length - 1, tier / 2)][tier % 4]));
		}
		if (n == FLOORS) {
			gold += 10000;
			points += 300;
			p.getInventory().offerOrDrop(new ItemStack(ModItems.STAFFS[ModItems.STAFFS.length - 1]));
			p.getServer().getPlayerManager().broadcast(Text.literal("[Система] " + p.getName().getString()
					+ " покорил Башню испытаний!").formatted(Formatting.GOLD), false);
		}
		m.gold += gold;
		m.points += points;
		MagicManager.markDirty(p);
		MagicManager.sync(p);
		say(p, "[Система] Этаж " + n + " пройден! +" + gold + " золота, +" + points
				+ " очк. Нажмите на ядро ещё раз, чтобы " + (n < FLOORS ? "подняться." : "выйти."), Formatting.GREEN);
	}
}
