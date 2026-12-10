package com.arcanum.magic;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.Random;

/** Задания горожан и короля: убить мобов, принести предметы, дойти до этажа подземелья. */
public final class Quests {
	private record Q(String id, String ru, int min, int max, int each) {}

	private static final Q[] CITIZEN_KILL = {
			new Q("minecraft:zombie", "зомби", 5, 12, 6), new Q("minecraft:skeleton", "скелетов", 5, 12, 7),
			new Q("minecraft:spider", "пауков", 5, 10, 7), new Q("minecraft:creeper", "криперов", 4, 8, 10),
			new Q("arcanum:goblin", "гоблинов", 4, 10, 10), new Q("arcanum:bandit", "разбойников", 3, 8, 14),
			new Q("arcanum:stone_miner", "каменных шахтёров", 3, 6, 25)};
	private static final Q[] FETCH = {
			new Q("minecraft:coal", "угля", 16, 48, 2), new Q("minecraft:iron_ingot", "железных слитков", 8, 24, 6),
			new Q("minecraft:oak_log", "дубовых брёвен", 20, 48, 1), new Q("minecraft:wheat", "пшеницы", 16, 40, 2),
			new Q("minecraft:leather", "кожи", 6, 16, 5), new Q("minecraft:bone", "костей", 10, 30, 3),
			new Q("arcanum:small_magestone", "малых магокамней", 3, 8, 30), new Q("minecraft:gold_ingot", "золотых слитков", 5, 12, 14),
			new Q("minecraft:diamond", "алмазов", 1, 4, 90)};
	private static final Q[] KING_KILL = {
			new Q("arcanum:orc", "орков", 6, 14, 25), new Q("arcanum:ghoul", "гулей", 6, 14, 22),
			new Q("arcanum:skeleton_knight", "скелетов-рыцарей", 5, 12, 30), new Q("arcanum:dark_knight", "тёмных рыцарей", 3, 6, 60),
			new Q("arcanum:cultist", "культистов", 5, 10, 35), new Q("minecraft:enderman", "эндерменов", 4, 8, 40)};
	private static final Q[] KING_FETCH = {
			new Q("arcanum:medium_magestone", "средних магокамней", 2, 5, 150), new Q("arcanum:large_magestone", "больших магокамней", 1, 2, 500),
			new Q("minecraft:diamond", "алмазов", 4, 10, 100), new Q("minecraft:emerald", "изумрудов", 6, 16, 60)};

	private static String ruName(String id) {
		for (Q[] arr : new Q[][]{CITIZEN_KILL, FETCH, KING_KILL, KING_FETCH}) for (Q q : arr) if (q.id.equals(id)) return q.ru;
		return id;
	}

	public static boolean has(PlayerMagic m) { return !m.qType.isEmpty(); }

	public static String describe(PlayerMagic m) {
		if (!has(m)) return "";
		int have = m.qType.equals("FLOOR") ? Math.min(m.qNeed, m.qHave) : m.qHave;
		return m.qText + " (" + (m.qType.equals("COLLECT") ? "в сумке" : have + "/" + m.qNeed) + ", награда " + m.qGold + " з.)";
	}

	public static void take(ServerPlayerEntity p, String role) {
		PlayerMagic m = MagicManager.data(p);
		if (has(m)) { say(p, "У вас уже есть задание. Сдайте или откажитесь."); return; }
		Random r = new Random();
		boolean king = role.equals("king");
		int kind = r.nextInt(king ? 3 : 2);
		m.qHave = 0;
		if (kind == 0) {
			Q q = pick(r, king ? KING_KILL : CITIZEN_KILL);
			m.qType = "KILL"; m.qTarget = q.id; m.qNeed = q.min + r.nextInt(q.max - q.min + 1);
			m.qGold = m.qNeed * q.each; m.qText = "Убить " + m.qNeed + " " + q.ru;
		} else if (kind == 1) {
			Q q = pick(r, king ? KING_FETCH : FETCH);
			m.qType = "COLLECT"; m.qTarget = q.id; m.qNeed = q.min + r.nextInt(q.max - q.min + 1);
			m.qGold = m.qNeed * q.each; m.qText = "Принести " + m.qNeed + " " + q.ru;
		} else {
			int floor = 5 + r.nextInt(30);
			m.qType = "FLOOR"; m.qTarget = "floor"; m.qNeed = floor;
			m.qGold = floor * 70; m.qText = "Дойти до " + floor + "-го этажа любого подземелья";
			m.qHave = 0;
			for (int b : m.best) m.qHave = Math.max(m.qHave, b);
		}
		m.qPoints = Math.max(1, m.qGold / 10);
		MagicManager.markDirty(p);
		say(p, "Задание: " + m.qText + ". Награда: " + m.qGold + " золота и " + m.qPoints + " очк.");
		MagicManager.sync(p);
	}

	private static Q pick(Random r, Q[] a) { return a[r.nextInt(a.length)]; }

	public static void drop(ServerPlayerEntity p) {
		PlayerMagic m = MagicManager.data(p);
		m.qType = ""; m.qText = ""; m.qHave = 0; m.qNeed = 0;
		MagicManager.markDirty(p);
		MagicManager.sync(p);
	}

	private static int count(ServerPlayerEntity p, String id) {
		int n = 0;
		for (int i = 0; i < p.getInventory().size(); i++) {
			ItemStack st = p.getInventory().getStack(i);
			if (!st.isEmpty() && Registries.ITEM.getId(st.getItem()).toString().equals(id)) n += st.getCount();
		}
		return n;
	}

	private static void remove(ServerPlayerEntity p, String id, int n) {
		for (int i = 0; i < p.getInventory().size() && n > 0; i++) {
			ItemStack st = p.getInventory().getStack(i);
			if (!st.isEmpty() && Registries.ITEM.getId(st.getItem()).toString().equals(id)) {
				int t = Math.min(n, st.getCount());
				st.decrement(t);
				n -= t;
			}
		}
	}

	public static void turnIn(ServerPlayerEntity p) {
		PlayerMagic m = MagicManager.data(p);
		if (!has(m)) { say(p, "У вас нет задания."); return; }
		switch (m.qType) {
			case "KILL" -> { if (m.qHave < m.qNeed) { say(p, "Ещё не выполнено: " + m.qHave + "/" + m.qNeed); return; } }
			case "COLLECT" -> {
				int c = count(p, m.qTarget);
				if (c < m.qNeed) { say(p, "Не хватает предметов: " + c + "/" + m.qNeed); return; }
				remove(p, m.qTarget, m.qNeed);
			}
			case "FLOOR" -> {
				int b = 0;
				for (int x : m.best) b = Math.max(b, x);
				if (b < m.qNeed) { say(p, "Вы дошли только до " + b + "-го этажа."); return; }
			}
			default -> { }
		}
		m.gold += m.qGold;
		m.points += m.qPoints;
		say(p, "Задание выполнено! +" + m.qGold + " золота, +" + m.qPoints + " очк.");
		m.qType = ""; m.qText = ""; m.qHave = 0; m.qNeed = 0;
		MagicManager.markDirty(p);
		MagicManager.sync(p);
	}

	public static void onKill(ServerPlayerEntity p, PlayerMagic m, LivingEntity dead) {
		if (!m.qType.equals("KILL")) return;
		Identifier id = Registries.ENTITY_TYPE.getId(dead.getType());
		if (id.toString().equals(m.qTarget) && m.qHave < m.qNeed) {
			m.qHave++;
			if (m.qHave >= m.qNeed) p.sendMessage(Text.literal("Задание выполнено — вернитесь к заказчику!").formatted(Formatting.GREEN), false);
		}
	}

	/** Вызывается при достижении этажа подземелья. */
	public static void onFloor(ServerPlayerEntity p, PlayerMagic m, int floor) {
		if (m.qType.equals("FLOOR")) m.qHave = Math.max(m.qHave, floor);
	}

	private static void say(ServerPlayerEntity p, String s) { p.sendMessage(Text.literal(s).formatted(Formatting.YELLOW), false); }
}
