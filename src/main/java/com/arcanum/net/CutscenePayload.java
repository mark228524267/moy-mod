package com.arcanum.net;

import com.arcanum.Arcanum;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Сервер → клиент: запустить катсцену первого каста заклинания spellId. */
public record CutscenePayload(String spellId) implements CustomPayload {
	public static final CustomPayload.Id<CutscenePayload> ID = new CustomPayload.Id<>(Arcanum.id("cutscene"));

	public static final PacketCodec<RegistryByteBuf, CutscenePayload> CODEC = new PacketCodec<>() {
		@Override
		public CutscenePayload decode(RegistryByteBuf b) { return new CutscenePayload(b.readString()); }

		@Override
		public void encode(RegistryByteBuf b, CutscenePayload v) { b.writeString(v.spellId); }
	};

	@Override
	public Id<? extends CustomPayload> getId() { return ID; }
}
