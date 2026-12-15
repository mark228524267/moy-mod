package com.arcanum.client;

import com.arcanum.ModEntities;
import com.arcanum.ModItems;
import com.arcanum.StaffItem;
import com.arcanum.Arcanum;
import com.arcanum.magic.Spells;
import com.arcanum.net.ActionPayload;
import com.arcanum.net.CutscenePayload;
import com.arcanum.net.OpenScreenPayload;
import com.arcanum.net.SyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import org.lwjgl.glfw.GLFW;

public class ArcanumClient implements ClientModInitializer {
	public static KeyBinding OPEN;
	public static KeyBinding TOGGLE_HUD;
	public static final KeyBinding[] CAST = new KeyBinding[4];

	@Override
	public void onInitializeClient() {
		OPEN = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.arcanum.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.arcanum"));
		TOGGLE_HUD = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.arcanum.hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.arcanum"));
		int[] keys = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V};
		for (int i = 0; i < 4; i++) {
			CAST[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.arcanum.cast" + (i + 1), InputUtil.Type.KEYSYM, keys[i], "key.categories.arcanum"));
		}

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null) { CutsceneClient.stop(mc); return; }
			CutsceneClient.tick(mc);
			while (TOGGLE_HUD.wasPressed()) InfoHud.visible = !InfoHud.visible;
			while (OPEN.wasPressed()) {
				if (mc.currentScreen == null) {
					ClientPlayNetworking.send(new ActionPayload("sync", "", 0));
					mc.setScreen(new SkillScreen());
				}
			}
			for (int i = 0; i < 4; i++) {
				while (CAST[i].wasPressed()) {
					if (mc.currentScreen == null) ClientPlayNetworking.send(new ActionPayload("cast", "", i));
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(SyncPayload.ID, (payload, context) -> {
			MinecraftClient mc = context.client();
			ClientState.apply(payload, mc.world == null ? 0 : mc.world.getTime());
		});
		ClientPlayNetworking.registerGlobalReceiver(CutscenePayload.ID, (payload, context) -> {
			var sp = Spells.BY_ID.get(payload.spellId());
			if (sp != null) CutsceneClient.start(sp);
		});
		ClientPlayNetworking.registerGlobalReceiver(OpenScreenPayload.ID, (payload, context) -> {
			MinecraftClient mc = context.client();
			if (payload.screen().equals("map")) mc.setScreen(new MapScreen());
			else mc.setScreen(new NpcScreen(payload.screen()));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());

		HudRenderCallback.EVENT.register((ctx, tickCounter) -> { Hud.render(ctx); InfoHud.render(ctx); CutsceneClient.render(ctx); });

		// модель посоха зависит от размера магокамня
		for (var staff : ModItems.STAFFS) {
			ModelPredicateProviderRegistry.register(staff, Arcanum.id("gem"), (stack, world, entity, seed) -> (float) StaffItem.gem(stack));
		}

		ClientModels.register();
		ClientModels.registerBosses();
		EntityRendererRegistry.register(ModEntities.DUNGEON_BOSS, ctx -> new HumanoidRenderer<>(ctx, "boss", 1.5f));
		for (String role : ModEntities.NPC_IDS) {
			EntityRendererRegistry.register(ModEntities.NPCS.get(role), ctx -> new HumanoidRenderer<>(ctx, role, 1.0f));
		}
		EntityRendererRegistry.register(ModEntities.STONE_MINER, StoneMinerRenderer::new);
		EntityRendererRegistry.register(ModEntities.MINE_WRAITH, MineWraithRenderer::new);
	}
}
