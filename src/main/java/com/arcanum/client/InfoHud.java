package com.arcanum.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

/** Панель мира и квеста, подсказка о цели и круглая мини-карта. */
public final class InfoHud {
	public static boolean visible = true;

	private static final int R = 36;
	private static final int[][] MAP = new int[R * 2 + 1][R * 2 + 1];
	private static long lastUpdate = -100;
	private static boolean underground;

	public static void render(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!visible || mc.player == null || mc.world == null || mc.options.hudHidden || mc.currentScreen != null
				|| mc.inGameHud.getDebugHud().shouldShowDebugHud()) return;
		info(ctx, mc);
		target(ctx, mc);
		minimap(ctx, mc);
	}

	private static void info(DrawContext ctx, MinecraftClient mc) {
		var font = mc.textRenderer;
		BlockPos p = mc.player.getBlockPos();
		String biome = mc.world.getBiome(p).getKey()
				.map(k -> Text.translatable("biome." + k.getValue().getNamespace() + "." + k.getValue().getPath()).getString())
				.orElse("?");
		long time = mc.world.getTimeOfDay();
		long day = time / 24000 + 1;
		long minutes = ((time % 24000) * 60 / 1000 + 360) % 1440;
		ctx.drawText(font, "FPS: " + mc.getCurrentFps(), 6, 6, 0xFFFFE066, true);
		ctx.drawText(font, "Биом: " + biome, 6, 16, 0xFFFFFFFF, true);
		ctx.drawText(font, String.format("Время: %02d:%02d   День: %d", minutes / 60, minutes % 60, day), 6, 26, 0xFFFFFFFF, true);
		ctx.drawText(font, "XYZ: " + p.getX() + " " + p.getY() + " " + p.getZ(), 6, 36, 0xFFBBBBBB, true);
		if (!ClientState.quest.isEmpty()) {
			String q = font.trimToWidth(ClientState.quest, 170);
			int width = Math.max(font.getWidth(q), font.getWidth("◆ Задание")) + 10;
			ctx.fill(4, 49, 4 + width, 74, 0x88000000);
			ctx.drawText(font, "◆ Задание", 8, 53, 0xFFFFD35A, true);
			ctx.drawText(font, q, 8, 63, 0xFFFFFFFF, true);
		}
		if (!ClientState.main.isEmpty()) {
			int y = ClientState.quest.isEmpty() ? 49 : 78;
			String q = font.trimToWidth(ClientState.main, 170);
			int width = Math.max(font.getWidth(q), font.getWidth("◆ Главный квест")) + 10;
			ctx.fill(4, y, 4 + width, y + 25, 0x88000000);
			ctx.drawText(font, "◆ Главный квест", 8, y + 4, 0xFF7FE8E0, true);
			ctx.drawText(font, q, 8, y + 14, 0xFFFFFFFF, true);
		}
	}

	private static void target(DrawContext ctx, MinecraftClient mc) {
		HitResult hit = mc.crosshairTarget;
		String name = null;
		float health = -1, max = 1;
		if (hit instanceof EntityHitResult e) {
			name = e.getEntity().getDisplayName().getString();
			if (e.getEntity() instanceof LivingEntity living) {
				health = living.getHealth();
				max = living.getMaxHealth();
			}
		} else if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
			name = mc.world.getBlockState(b.getBlockPos()).getBlock().getName().getString();
		}
		if (name == null) return;
		var font = mc.textRenderer;
		int cx = mc.getWindow().getScaledWidth() / 2;
		int width = Math.max(font.getWidth(name) + 12, 110);
		int x = cx - width / 2;
		ctx.fill(x, 4, x + width, health >= 0 ? 34 : 18, 0xAA101020);
		ctx.drawText(font, name, cx - font.getWidth(name) / 2, 7, 0xFFFFFFFF, true);
		if (health >= 0) {
			int bar = (int) ((width - 8) * Math.max(0f, Math.min(1f, health / max)));
			ctx.fill(x + 4, 18, x + width - 4, 21, 0xFF401010);
			ctx.fill(x + 4, 18, x + 4 + bar, 21, 0xFFE04040);
			String hp = (int) Math.ceil(health) + " / " + (int) Math.ceil(max);
			ctx.drawText(font, hp, cx - font.getWidth(hp) / 2, 24, 0xFFFF9090, true);
		}
	}

	private static void update(MinecraftClient mc) {
		BlockPos p = mc.player.getBlockPos();
		underground = p.getY() < mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, p.getX(), p.getZ()) - 12;
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				int x = p.getX() + dx, z = p.getZ() + dz;
				int color = 0xFF202028;
				if (mc.world.isChunkLoaded(x >> 4, z >> 4)) {
					int y = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
					pos.set(x, y, z);
					BlockState state = mc.world.getBlockState(pos);
					int rgb = state.getMapColor(mc.world, pos).color;
					// тень по перепаду высоты с северным соседом
					int north = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z - 1) - 1;
					int shade = y > north ? 100 : y < north ? 70 : 86;
					color = 0xFF000000
							| (((rgb >> 16) & 255) * shade / 100) << 16
							| (((rgb >> 8) & 255) * shade / 100) << 8
							| ((rgb & 255) * shade / 100);
				}
				MAP[dx + R][dz + R] = color;
			}
		}
	}

	private static void minimap(DrawContext ctx, MinecraftClient mc) {
		long now = mc.world.getTime();
		if (Math.abs(now - lastUpdate) >= 10) {
			lastUpdate = now;
			update(mc);
		}
		if (underground) return;
		var font = mc.textRenderer;
		int cx = mc.getWindow().getScaledWidth() - R - 8;
		// значки эффектов ванильной игры тоже живут в правом верхнем углу
		int cy = R + (mc.player.getStatusEffects().isEmpty() ? 8 : 58);
		for (int dz = -R; dz <= R; dz++) {
			int half = (int) Math.sqrt(R * R - dz * dz);
			ctx.fill(cx - half - 2, cy + dz, cx + half + 3, cy + dz + 1, 0xFF2A3560);
			int start = -half;
			for (int dx = -half + 1; dx <= half + 1; dx++) {
				if (dx > half || MAP[dx + R][dz + R] != MAP[start + R][dz + R]) {
					ctx.fill(cx + start, cy + dz, cx + dx, cy + dz + 1, MAP[start + R][dz + R]);
					start = dx;
				}
			}
		}
		// стрелка взгляда
		double yaw = Math.toRadians(mc.player.getYaw());
		for (int i = 0; i <= 6; i++) {
			int x = cx + (int) Math.round(-Math.sin(yaw) * i), y = cy + (int) Math.round(Math.cos(yaw) * i);
			ctx.fill(x, y, x + 1, y + 1, 0xFFFFFFFF);
		}
		ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFF3030);
		ctx.drawText(font, "С", cx - 3, cy - R - 3, 0xFFFFFFFF, true);
		ctx.drawText(font, "Ю", cx - 3, cy + R - 5, 0xFFFFFFFF, true);
		ctx.drawText(font, "З", cx - R - 3, cy - 4, 0xFFFFFFFF, true);
		ctx.drawText(font, "В", cx + R - 3, cy - 4, 0xFFFFFFFF, true);
	}
}
