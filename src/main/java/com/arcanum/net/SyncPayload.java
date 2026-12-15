package com.arcanum.net;

import com.arcanum.Arcanum;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.LinkedHashMap;
import java.util.Map;

/** Сервер → клиент: полное состояние магии игрока. cd — остаток перезарядки слотов в тиках. */
public record SyncPayload(int points, int mana, int maxMana, int gold, String quest, Map<String, Integer> levels, String[] slots, int[] cd, String main)
		implements CustomPayload {
	public static final CustomPayload.Id<SyncPayload> ID = new CustomPayload.Id<>(Arcanum.id("sync"));

	public static final PacketCodec<RegistryByteBuf, SyncPayload> CODEC = new PacketCodec<>() {
		@Override
		public SyncPayload decode(RegistryByteBuf b) {
			int points = b.readVarInt(), mana = b.readVarInt(), max = b.readVarInt(), gold = b.readVarInt();
			String quest = b.readString();
			int n = b.readVarInt();
			Map<String, Integer> lv = new LinkedHashMap<>();
			for (int i = 0; i < n; i++) lv.put(b.readString(), b.readVarInt());
			String[] sl = new String[4];
			int[] cd = new int[4];
			for (int i = 0; i < 4; i++) { sl[i] = b.readString(); cd[i] = b.readVarInt(); }
			return new SyncPayload(points, mana, max, gold, quest, lv, sl, cd, b.readString());
		}

		@Override
		public void encode(RegistryByteBuf b, SyncPayload v) {
			b.writeVarInt(v.points);
			b.writeVarInt(v.mana);
			b.writeVarInt(v.maxMana);
			b.writeVarInt(v.gold);
			b.writeString(v.quest);
			b.writeVarInt(v.levels.size());
			for (Map.Entry<String, Integer> e : v.levels.entrySet()) {
				b.writeString(e.getKey());
				b.writeVarInt(e.getValue());
			}
			for (int i = 0; i < 4; i++) {
				b.writeString(v.slots[i]);
				b.writeVarInt(v.cd[i]);
			}
			b.writeString(v.main);
		}
	};

	@Override
	public Id<? extends CustomPayload> getId() { return ID; }
}
