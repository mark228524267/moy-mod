package com.arcanum.net;

import com.arcanum.Arcanum;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Клиент → сервер: действие "cast" (n = слот), "learn" (arg = id навыка), "bind" (arg = id заклинания, n = слот), "sync". */
public record ActionPayload(String action, String arg, int n) implements CustomPayload {
	public static final CustomPayload.Id<ActionPayload> ID = new CustomPayload.Id<>(Arcanum.id("action"));

	public static final PacketCodec<RegistryByteBuf, ActionPayload> CODEC = new PacketCodec<>() {
		@Override
		public ActionPayload decode(RegistryByteBuf b) { return new ActionPayload(b.readString(), b.readString(), b.readVarInt()); }

		@Override
		public void encode(RegistryByteBuf b, ActionPayload v) {
			b.writeString(v.action);
			b.writeString(v.arg);
			b.writeVarInt(v.n);
		}
	};

	@Override
	public Id<? extends CustomPayload> getId() { return ID; }
}
