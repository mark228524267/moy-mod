package com.arcanum.magic;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;

import java.util.*;

/** Данные магии одного игрока (хранятся в мире). mana, cd и busyUntil — временные. */
public final class PlayerMagic {
	public int points = 3;
	public int gold = 100;
	public boolean gotKit = false;
	public String qType = "", qTarget = "", qText = "";
	public int qNeed, qHave, qGold, qPoints;
	/** Максимальный достигнутый этаж каждого из подземелий. */
	public final int[] best = new int[com.arcanum.world.Cities.COUNT];
	public final Map<String, Integer> lvl = new HashMap<>();
	public final Set<String> seen = new HashSet<>();
	public final String[] slots = {"", "", "", "", "", "", "", ""};

	public double mana = -1;               // -1 = ещё не инициализирована
	public final Map<String, Long> cd = new HashMap<>();
	public long busyUntil = 0;

	public int level(String id) { return lvl.getOrDefault(id, 0); }

	public NbtCompound toNbt() {
		NbtCompound n = new NbtCompound();
		n.putInt("points", points);
		n.putInt("gold", gold);
		n.putBoolean("kit", gotKit);
		n.putString("qType", qType); n.putString("qTarget", qTarget); n.putString("qText", qText);
		n.putInt("qNeed", qNeed); n.putInt("qHave", qHave); n.putInt("qGold", qGold); n.putInt("qPoints", qPoints);
		n.putIntArray("best", best);
		NbtCompound l = new NbtCompound();
		for (Map.Entry<String, Integer> e : lvl.entrySet()) l.putInt(e.getKey(), e.getValue());
		n.put("lvl", l);
		NbtList s = new NbtList();
		for (String x : seen) s.add(NbtString.of(x));
		n.put("seen", s);
		NbtList sl = new NbtList();
		for (String x : slots) sl.add(NbtString.of(x));
		n.put("slots", sl);
		return n;
	}

	public static PlayerMagic fromNbt(NbtCompound n) {
		PlayerMagic m = new PlayerMagic();
		m.points = n.getInt("points");
		m.gold = n.contains("gold") ? n.getInt("gold") : 100;
		m.gotKit = n.getBoolean("kit");
		m.qType = n.getString("qType"); m.qTarget = n.getString("qTarget"); m.qText = n.getString("qText");
		m.qNeed = n.getInt("qNeed"); m.qHave = n.getInt("qHave"); m.qGold = n.getInt("qGold"); m.qPoints = n.getInt("qPoints");
		int[] bs = n.getIntArray("best");
		for (int i = 0; i < bs.length && i < m.best.length; i++) m.best[i] = bs[i];
		NbtCompound l = n.getCompound("lvl");
		for (String k : l.getKeys()) m.lvl.put(k, l.getInt(k));
		NbtList s = n.getList("seen", NbtElement.STRING_TYPE);
		for (int i = 0; i < s.size(); i++) m.seen.add(s.getString(i));
		NbtList sl = n.getList("slots", NbtElement.STRING_TYPE);
		for (int i = 0; i < sl.size() && i < m.slots.length; i++) m.slots[i] = sl.getString(i);
		return m;
	}
}
