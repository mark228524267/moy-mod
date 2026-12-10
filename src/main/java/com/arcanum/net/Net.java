package com.arcanum.net;

import com.arcanum.magic.MagicManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class Net {
	public static void init() {
		PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CutscenePayload.ID, CutscenePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(OpenScreenPayload.ID, OpenScreenPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ActionPayload.ID, ActionPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ActionPayload.ID, (payload, context) -> {
			var p = context.player();
			switch (payload.action()) {
				case "cast" -> MagicManager.cast(p, payload.n());
				case "learn" -> MagicManager.learn(p, payload.arg());
				case "bind" -> MagicManager.bind(p, payload.arg(), payload.n());
				case "sync" -> MagicManager.sync(p);
				default -> com.arcanum.magic.Economy.handle(p, payload.action(), payload.arg());
			}
		});
	}
}
