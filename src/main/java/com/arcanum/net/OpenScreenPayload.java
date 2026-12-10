package com.arcanum.net;

import com.arcanum.Arcanum;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Сервер → клиент: открыть экран ("map", "citizen", "smith", "merchant", "king", "guard"). */
public record OpenScreenPayload(String screen) implements CustomPayload {
	public static final CustomPayload.Id<OpenScreenPayload> ID = new CustomPayload.Id<>(Arcanum.id("open_screen"));

	public static final PacketCodec<RegistryByteBuf, OpenScreenPayload> CODEC = new PacketCodec<>() {
		@Override
		public OpenScreenPayload decode(RegistryByteBuf b) { return new OpenScreenPayload(b.readString()); }

		@Override
		public void encode(RegistryByteBuf b, OpenScreenPayload v) { b.writeString(v.screen); }
	};

	@Override
	public Id<? extends CustomPayload> getId() { return ID; }
}
