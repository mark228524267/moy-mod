package com.arcanum.magic;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Постоянное хранилище магии всех игроков (сохраняется вместе с миром). */
public class MagicState extends PersistentState {
	public final Map<UUID, PlayerMagic> players = new HashMap<>();

	private static final PersistentState.Type<MagicState> TYPE =
			new PersistentState.Type<>(MagicState::new, MagicState::fromNbt, null);

	public static MagicState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "arcanum_magic");
	}

	public static MagicState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		MagicState st = new MagicState();
		NbtCompound all = nbt.getCompound("players");
		for (String k : all.getKeys()) {
			try {
				st.players.put(UUID.fromString(k), PlayerMagic.fromNbt(all.getCompound(k)));
			} catch (IllegalArgumentException ignored) {}
		}
		return st;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		NbtCompound all = new NbtCompound();
		for (Map.Entry<UUID, PlayerMagic> e : players.entrySet()) all.put(e.getKey().toString(), e.getValue().toNbt());
		nbt.put("players", all);
		return nbt;
	}
}
