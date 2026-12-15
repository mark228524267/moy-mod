package com.arcanum.client;

import com.arcanum.magic.Spell;
import com.arcanum.magic.Spells;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Полоска маны, очки прокачки и 4 слота заклинаний. */
public final class Hud {
	public static void render(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || mc.world == null || mc.options.hudHidden || mc.currentScreen != null) return;
		var font = mc.textRenderer;
		int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();

		// мана (слева внизу) и очки
		int bx = 8, by = h - 16, bw = 100;
		ctx.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
		ctx.fill(bx, by, bx + bw, by + 6, 0xFF1B2A4A);
		int fill = ClientState.maxMana <= 0 ? 0 : (int) (bw * Math.min(1f, ClientState.mana / (float) ClientState.maxMana));
		ctx.fill(bx, by, bx + fill, by + 6, 0xFF3FA7FF);
		ctx.drawText(font, "Мана " + ClientState.mana + "/" + ClientState.maxMana, bx, by - 10, 0xFF9FD0FF, true);
		ctx.drawText(font, "Золото: " + ClientState.gold, bx, by - 32, 0xFFFFE066, true);
		if (!InfoHud.visible && !ClientState.quest.isEmpty()) ctx.drawText(font, font.trimToWidth("Задание: " + ClientState.quest, 300), bx, by - 43, 0xFFB5F5B5, true);
		ctx.drawText(font, "Очки: " + ClientState.points + "  [" + ArcanumClient.OPEN.getBoundKeyLocalizedText().getString() + "]",
				bx, by - 21, 0xFFFFD35A, true);

		// слоты заклинаний (справа)
		long now = mc.world.getTime();
		for (int i = 0; i < 4; i++) {
			int x = w - 112, y = h / 2 - 48 + i * 24;
			String id = ClientState.slots[i];
			Spell sp = id.isEmpty() ? null : Spells.BY_ID.get(id);
			ctx.fill(x, y, x + 108, y + 20, 0x99000000);
			int col = sp == null ? 0xFF555555 : 0xFF000000 | sp.school().color;
			ctx.fill(x, y, x + 3, y + 20, col);
			String key = ArcanumClient.CAST[i].getBoundKeyLocalizedText().getString();
			ctx.drawText(font, key, x + 6, y + 6, 0xFFFFFFFF, true);
			if (sp == null) {
				ctx.drawText(font, "— пусто —", x + 22, y + 6, 0xFF777777, true);
			} else {
				ctx.drawText(font, font.trimToWidth(sp.name(), 82), x + 22, y + 6, 0xFFFFFFFF, true);
				long left = ClientState.cdEnd[i] - now;
				if (left > 0) {
					ctx.fill(x + 3, y, x + 108, y + 20, 0xAA000000);
					ctx.drawText(font, String.format("%.1f", left / 20.0), x + 90, y + 6, 0xFFFF9090, true);
				}
			}
		}
	}
}
