package com.arcanum.client;

import com.arcanum.magic.Shop;
import com.arcanum.net.ActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Диалог с жителем: задания (горожанин, король), магазин (кузнец, торговец) или болтовня (стражник). */
public class NpcScreen extends Screen {
	private final String role;
	private int scroll = 0;

	private record Btn(int x, int y, int w, int h, Runnable act) {}

	private final List<Btn> btns = new ArrayList<>();

	public NpcScreen(String role) {
		super(Text.literal("Беседа"));
		this.role = role;
	}

	@Override public boolean shouldPause() { return false; }

	private String title() {
		return switch (role) {
			case "citizen" -> "Горожанин";
			case "smith" -> "Кузнец";
			case "merchant" -> "Торговец";
			case "king" -> "Король";
			default -> "Стражник";
		};
	}

	private String greeting() {
		return switch (role) {
			case "citizen" -> "Добрый день, путник! Работы хватает всем. Не поможешь советом и мечом?";
			case "smith" -> "Лучшая сталь на всём материке! Мечи, доспехи — выбирай.";
			case "merchant" -> "Продаю эликсиры и посохи, а магокамни покупаю по хорошей цене.";
			case "king" -> "Я рад видеть героя в моём городе. У королевства есть дела для достойных.";
			default -> "Подземелье неподалёку: сто этажей, и на каждом свой страж. Идите туда с хорошим оружием. Дорога выложена от городских ворот.";
		};
	}

	private void btn(DrawContext ctx, int x, int y, int w, int h, String text, boolean enabled, int mx, int my, Runnable act) {
		boolean hover = enabled && mx >= x && mx < x + w && my >= y && my < y + h;
		ctx.fill(x, y, x + w, y + h, !enabled ? 0xFF22222C : hover ? 0xFF2F5E3A : 0xFF1F4A2A);
		ctx.drawBorder(x, y, w, h, 0xFF555566);
		ctx.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(text, w - 6), x + w / 2, y + (h - 8) / 2, enabled ? 0xFFFFFFFF : 0xFF888888);
		if (enabled) btns.add(new Btn(x, y, w, h, act));
	}

	private void send(String action, String arg) {
		ClientPlayNetworking.send(new ActionPayload(action, arg, 0));
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		btns.clear();
		ctx.fill(0, 0, width, height, 0xCC07070F);
		int pw = Math.min(width - 16, 420), ph = Math.min(height - 16, 260);
		int x0 = (width - pw) / 2, y0 = (height - ph) / 2;
		ctx.fill(x0, y0, x0 + pw, y0 + ph, 0xF0161620);
		ctx.drawBorder(x0, y0, pw, ph, 0xFFC9A44A);
		ctx.drawText(textRenderer, title(), x0 + 8, y0 + 8, 0xFFFFD35A, true);
		String gold = "Золото: " + ClientState.gold;
		ctx.drawText(textRenderer, gold, x0 + pw - 8 - textRenderer.getWidth(gold), y0 + 8, 0xFFFFE066, true);
		int yy = y0 + 24;
		for (OrderedText line : textRenderer.wrapLines(Text.literal(greeting()), pw - 16)) {
			ctx.drawText(textRenderer, line, x0 + 8, yy, 0xFFCCCCDD, true);
			yy += 10;
		}
		yy += 6;
		switch (role) {
			case "citizen", "king" -> {
				if (ClientState.quest.isEmpty()) {
					ctx.drawText(textRenderer, "У вас нет активного задания.", x0 + 8, yy, 0xFF9999AA, true);
					btn(ctx, x0 + 8, yy + 16, 160, 18, "Взять задание", true, mx, my, () -> send("quest_take", role));
				} else {
					for (OrderedText line : textRenderer.wrapLines(Text.literal("Задание: " + ClientState.quest), pw - 16)) {
						ctx.drawText(textRenderer, line, x0 + 8, yy, 0xFFB5F5B5, true);
						yy += 10;
					}
					btn(ctx, x0 + 8, yy + 8, 160, 18, "Сдать задание", true, mx, my, () -> send("quest_turn", ""));
					btn(ctx, x0 + 176, yy + 8, 120, 18, "Отказаться", true, mx, my, () -> send("quest_drop", ""));
				}
			}
			case "smith", "merchant" -> {
				List<Shop.Entry> list = Shop.of(role);
				int top = yy, bottom = y0 + ph - (role.equals("merchant") ? 30 : 8);
				int rowH = 20, visible = Math.max(1, (bottom - top) / rowH);
				scroll = Math.max(0, Math.min(scroll, Math.max(0, list.size() - visible)));
				for (int i = 0; i < visible && i + scroll < list.size(); i++) {
					Shop.Entry e = list.get(i + scroll);
					int ry = top + i * rowH;
					ctx.fill(x0 + 6, ry, x0 + pw - 6, ry + rowH - 2, 0xFF1E1E2A);
					ctx.drawText(textRenderer, textRenderer.trimToWidth(e.name(), pw - 150), x0 + 10, ry + 6, 0xFFFFFFFF, true);
					boolean ok = ClientState.gold >= e.price();
					btn(ctx, x0 + pw - 130, ry + 1, 120, rowH - 4, "Купить · " + e.price() + " з.", ok, mx, my, () -> send("buy", e.id()));
				}
				if (role.equals("merchant")) {
					btn(ctx, x0 + 8, y0 + ph - 26, 220, 18, "Продать все магокамни (40/160/600)", true, mx, my, () -> send("sell", ""));
				}
				if (list.size() > visible) ctx.drawText(textRenderer, "колёсико мыши — прокрутка", x0 + pw - 8 - textRenderer.getWidth("колёсико мыши — прокрутка"), y0 + ph - 12, 0xFF666677, false);
			}
			default -> ctx.drawText(textRenderer, "Карта материка — в вашей сумке (ПКМ).", x0 + 8, yy, 0xFF9999AA, true);
		}
		btn(ctx, x0 + pw - 70, y0 + ph - 24 + (role.equals("merchant") || role.equals("smith") ? -4 : 0), 62, 16, "Закрыть", true, mx, my, this::close);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		for (int i = btns.size() - 1; i >= 0; i--) {
			Btn b = btns.get(i);
			if (mx >= b.x() && mx < b.x() + b.w() && my >= b.y() && my < b.y() + b.h()) {
				b.act().run();
				return true;
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scroll -= (int) Math.signum(v);
		if (scroll < 0) scroll = 0;
		return true;
	}
}
