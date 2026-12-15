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
	private static final int FLOORS = 50, HALF = 10, STEP = 5, BASE = 60;

	/** Пять зон по 10 этажей. */
	private static final Block[] WALLS = {Blocks.MOSSY_STONE_BRICKS, Blocks.CUT_SANDSTONE, Blocks.PRISMARINE_BRICKS,
			Blocks.NETHER_BRICKS, Blocks.PURPUR_BLOCK};
	private static final String[] ZONE = {"Заросшие залы", "Песчаные гробницы", "Затонувшие палаты", "Адская кузня", "Звёздный предел"};
	private static final String[][] MOBS = {{"goblin", "bandit"}, {"ghoul", "skeleton_knight"}, {"orc", "cultist"},
			{"werewolf", "necromancer"}, {"dark_knight", "shadow_assassin"}};
	private static final String[] CHAMPIONS = {"orc", "skeleton_knight", "golem_guardian", "minotaur", "necromancer",
			"werewolf", "cyclops", "ice_giant", "shadow_assassin", "dark_knight"};

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Tower::tick);
	}

	private static int floorY(int n) { return BASE + (n - 1) * STEP; }

	/** Строит по одному этажу за тик, когда игрок рядом. */
	private static void tick(MinecraftServer server) {
		ServerWorld ow = server.getOverworld();
		if (!ContinentGenerator.isContinent(ow)) return;
		WorldState st = WorldState.get(server);
		if (st.has("tower_done")) return;
		boolean near = false;
		for (ServerPlayerEntity p : ow.getPlayers()) {
			double dx = p.getX() - X, dz = p.getZ() - Z;
			if (dx * dx + dz * dz < 450 * 450) near = true;
		}
		if (!near) return;
		for (int n = 1; n <= FLOORS; n++) {
			if (st.has("tower_f" + n)) continue;
			buildFloor(ow, n);
			st.add("tower_f" + n);
			return;
		}
		finish(ow);
		st.add("tower_done");
		for (ServerPlayerEntity p : ow.getPlayers()) {
			p.sendMessage(Text.literal("[Система] К северу от столицы поднялась Башня испытаний: X " + X + ", Z " + Z)
					.formatted(Formatting.LIGHT_PURPLE), false);
		}
	}

	private static void set(ServerWorld w, int x, int y, int z, Block b) {
		w.setBlockState(new BlockPos(x, y, z), b.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	private static void buildFloor(ServerWorld w, int n) {
		int y = floorY(n), zone = (n - 1) / 10;
		Block wall = WALLS[zone];
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				boolean edge = Math.abs(dx) == HALF || Math.abs(dz) == HALF;
				boolean corner = Math.abs(dx) == HALF && Math.abs(dz) == HALF;
				boolean lamp = !edge && Math.floorMod(dx, 6) == 3 && Math.floorMod(dz, 6) == 3;
				set(w, X + dx, y, Z + dz, lamp ? Blocks.SEA_LANTERN : edge ? Blocks.POLISHED_DEEPSLATE : wall);
				for (int h = 1; h < STEP; h++) {
					Block b = Blocks.AIR;
					if (corner) b = Blocks.POLISHED_DEEPSLATE;
					else if (edge) {
						int along = Math.abs(dx) == HALF ? dz : dx;
						boolean window = (h == 2 || h == 3) && Math.floorMod(along, 5) == 0;
						b = window ? Blocks.PURPLE_STAINED_GLASS : wall;
					}
					set(w, X + dx, y + h, Z + dz, b);
				}
			}
		}
		set(w, X, y + 1, Z, ModBlocks.TRIAL_CORE);
	}

	/** Крыша, шпиль, парящее кольцо и вход у подножия. */
	private static void finish(ServerWorld w) {
		int top = floorY(FLOORS) + STEP;
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				set(w, X + dx, top, Z + dz, Blocks.POLISHED_DEEPSLATE);
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r > 8.5 && r < 10.2) set(w, X + dx, top + 4, Z + dz, Blocks.AMETHYST_BLOCK);
			}
		}
		for (int h = 1; h <= 7; h++) set(w, X, top + h, Z, h == 7 ? Blocks.SEA_LANTERN : Blocks.AMETHYST_BLOCK);

		int ez = Z + HALF + 4;
		w.getChunk(X >> 4, ez >> 4);
		int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, X, ez);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				set(w, X + dx, y - 1, ez + dz, Blocks.POLISHED_DEEPSLATE);
				for (int h = 0; h < 4; h++) set(w, X + dx, y + h, ez + dz, Blocks.AIR);
			}
		}
		for (int h = 0; h < 4; h++) {
			set(w, X - 2, y + h, ez - 2, Blocks.CRYING_OBSIDIAN);
			set(w, X + 2, y + h, ez - 2, Blocks.CRYING_OBSIDIAN);
		}
		set(w, X, y, ez - 2, ModBlocks.TRIAL_CORE);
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
		if (w.getRegistryKey() != World.OVERWORLD || Math.abs(pos.getX() - X) > HALF + 6 || Math.abs(pos.getZ() - Z) > HALF + 6) return;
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
		int ez = Z + HALF + 4;
		w.getChunk(X >> 4, ez >> 4);
		int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, X, ez + 1);
		p.teleport(w, X + 0.5, y, ez + 1.5, 180, 0);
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
