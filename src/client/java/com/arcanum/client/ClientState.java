package com.arcanum.client;

import com.arcanum.net.SyncPayload;

import java.util.HashMap;
import java.util.Map;

/** Копия магического состояния игрока на клиенте (приходит с сервера). */
public final class ClientState {
	public static int points, mana, maxMana = 50;
	public static Map<String, Integer> levels = new HashMap<>();
	public static String[] slots = {"", "", "", ""};
	public static final long[] cdEnd = new long[4];

	public static int level(String id) { return levels.getOrDefault(id, 0); }

	public static void apply(SyncPayload p, long now) {
		points = p.points();
		mana = p.mana();
		maxMana = p.maxMana();
		levels = new HashMap<>(p.levels());
		slots = p.slots().clone();
		for (int i = 0; i < 4; i++) cdEnd[i] = now + p.cd()[i];
	}

	public static void reset() {
		points = 0;
		mana = 0;
		maxMana = 50;
		levels = new HashMap<>();
		slots = new String[]{"", "", "", ""};
		for (int i = 0; i < 4; i++) cdEnd[i] = 0;
	}
}
