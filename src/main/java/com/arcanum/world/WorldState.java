package com.arcanum.world;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashSet;
import java.util.Set;

/** Что уже построено в мире: города, входы в подземелья, этажи, убитые боссы. */
public class WorldState extends PersistentState {
	private final Set<String> flags = new HashSet<>();

	private static final PersistentState.Type<WorldState> TYPE =
			new PersistentState.Type<>(WorldState::new, WorldState::fromNbt, null);

	public static WorldState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "arcanum_world");
	}

	public boolean has(String f) { return flags.contains(f); }

	/** Все отметки с таким началом, по алфавиту. */
	public java.util.List<String> withPrefix(String prefix) {
		return flags.stream().filter(f -> f.startsWith(prefix)).sorted().toList();
	}

	public void add(String f) {
		if (flags.add(f)) markDirty();
	}

	public static WorldState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		WorldState s = new WorldState();
		NbtList l = nbt.getList("flags", NbtElement.STRING_TYPE);
		for (int i = 0; i < l.size(); i++) s.flags.add(l.getString(i));
		return s;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		NbtList l = new NbtList();
		for (String f : flags) l.add(NbtString.of(f));
		nbt.put("flags", l);
		return nbt;
	}
}
