package com.arcanum.client;

import com.arcanum.StaffItem;
import com.arcanum.magic.School;
import com.arcanum.magic.Skill;
import com.arcanum.magic.Skills;
import com.arcanum.net.ActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Меню прокачки (клавиша R): вкладки школ магии и характеристик, дерево навыков, привязка к слотам. */
public class SkillScreen extends Screen {
	private static String group = School.WATER.name();
	private Skill selected;
	private int scroll = 0;
	private int treeTop, treeBottom;

	private record Btn(int x, int y, int w, int h, Runnable act) {}

	private final List<Btn> btns = new ArrayList<>();

	public SkillScreen() { super(Text.literal("Магия")); }

	@Override public boolean shouldPause() { return false; }

	private static String[] groups() {
		List<String> g = new ArrayList<>();
		for (School s : School.values()) g.add(s.name());
		g.add(Skills.STATS);
		return g.toArray(new String[0]);
	}

	private static String label(String g) {
		if (g.equals(Skills.STATS)) return "Навыки";
		School s = School.valueOf(g);
		return s == School.LIGHTNING ? "Молния" : s.ru;
	}

	private static int color(String g) {
		return g.equals(Skills.STATS) ? 0xFFD9D9D9 : 0xFF000000 | School.valueOf(g).color;
	}

	private void btn(DrawContext ctx, int x, int y, int w, int h, String text, int fg, int bg, int mx, int my, Runnable act) {
		boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
		ctx.fill(x, y, x + w, y + h, hover ? (bg | 0x00303030) : bg);
		ctx.drawBorder(x, y, w, h, 0xFF555566);
		ctx.drawCenteredTextWithShadow(textRenderer, text, x + w / 2, y + (h - 8) / 2, fg);
		if (act != null) btns.add(new Btn(x, y, w, h, act));
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		btns.clear();
		ctx.fill(0, 0, width, height, 0xCC07070F);
		int pw = Math.min(width - 16, 470), ph = Math.min(height - 16, 280);
		int x0 = (width - pw) / 2, y0 = (height - ph) / 2;
		ctx.fill(x0, y0, x0 + pw, y0 + ph, 0xF0141420);
		ctx.drawBorder(x0, y0, pw, ph, color(group));

		// вкладки
		String[] gs = groups();
		int tw = pw / gs.length;
		for (int i = 0; i < gs.length; i++) {
			final String g = gs[i];
			boolean cur = g.equals(group);
			btn(ctx, x0 + i * tw, y0, tw, 18, label(g), cur ? 0xFFFFFFFF : color(g), cur ? 0xFF2A2A44 : 0xFF181826, mx, my, () -> {
				group = g;
				selected = null;
				scroll = 0;
			});
		}
		ctx.drawText(textRenderer, "Очки: " + ClientState.points, x0 + 6, y0 + 22, 0xFFFFD35A, true);
		ctx.drawText(textRenderer, "Мана: " + ClientState.mana + "/" + ClientState.maxMana, x0 + 80, y0 + 22, 0xFF9FD0FF, true);
		ItemStack hand = client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
		String staffTxt = hand.getItem() instanceof StaffItem ? "Посох: макс. ур. заклинаний " + StaffItem.levelCap(hand)
				: "Без посоха: заклинания ур.1";
		ctx.drawText(textRenderer, staffTxt, x0 + pw - 6 - textRenderer.getWidth(staffTxt), y0 + 22, 0xFFE0B0FF, true);

		// дерево (прокручивается колёсиком мыши)
		List<Skill> list = Skills.group(group);
		int maxCol = 0, maxRow = 0;
		for (Skill s : list) { maxCol = Math.max(maxCol, s.col()); maxRow = Math.max(maxRow, s.row()); }
		int sx = 84, sy = 40, bs = 22;
		int treeX = x0 + pw / 2 - (maxCol * sx) / 2 - bs / 2;
		treeTop = y0 + 36;
		treeBottom = y0 + ph - 66;
		int contentH = (maxRow + 1) * sy + 4;
		scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - (treeBottom - treeTop))));
		int treeY = treeTop - scroll + 2;
		int gc = color(group);
		ctx.enableScissor(x0 + 2, treeTop, x0 + pw - 2, treeBottom);

		for (Skill s : list) {
			if (s.parent() == null) continue;
			Skill p = Skills.BY_ID.get(s.parent());
			int px = treeX + p.col() * sx + bs / 2, py = treeY + p.row() * sy + bs;
			int cx = treeX + s.col() * sx + bs / 2, cy = treeY + s.row() * sy;
			int mid = (py + cy) / 2;
			int lc = ClientState.level(p.id()) > 0 ? gc : 0xFF444455;
			ctx.drawVerticalLine(px, py, mid, lc);
			ctx.drawHorizontalLine(Math.min(px, cx), Math.max(px, cx), mid, lc);
			ctx.drawVerticalLine(cx, mid, cy, lc);
		}
		for (Skill s : list) {
			int nx = treeX + s.col() * sx, ny = treeY + s.row() * sy;
			if (ny + bs + 12 < treeTop || ny > treeBottom) continue;
			int lv = ClientState.level(s.id());
			boolean unlocked = s.parent() == null || ClientState.level(s.parent()) > 0;
			boolean afford = unlocked && lv < s.max() && ClientState.points >= s.priceFor(lv);
			int border = lv > 0 ? gc : unlocked ? 0xFF9A9AB0 : 0xFF3A3A48;
			ctx.fill(nx, ny, nx + bs, ny + bs, lv > 0 ? 0xFF22223A : 0xFF16161F);
			ctx.drawBorder(nx, ny, bs, bs, border);
			if (s == selected) ctx.drawBorder(nx - 2, ny - 2, bs + 4, bs + 4, 0xFFFFFFFF);
			if (afford) ctx.drawBorder(nx + 1, ny + 1, bs - 2, bs - 2, 0xFF55FF55);
			String initials = s.name().replace("Мастерство: ", "").substring(0, 1);
			ctx.drawCenteredTextWithShadow(textRenderer, s.group().equals(Skills.STATS) || s.spell() != null ? initials : "★",
					nx + bs / 2, ny + 3, lv > 0 ? gc : 0xFF888899);
			ctx.drawCenteredTextWithShadow(textRenderer, lv + "/" + s.max(), nx + bs / 2, ny + 12, lv > 0 ? 0xFFFFFFFF : 0xFF777788);
			ctx.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(s.name().replace("Мастерство: ", "★ "), sx - 4),
					nx + bs / 2, ny + bs + 2, unlocked ? 0xFFDDDDEE : 0xFF666677);
			final Skill fs = s;
			if (ny + bs > treeTop && ny < treeBottom) btns.add(new Btn(nx, Math.max(ny, treeTop), bs, bs, () -> selected = fs));
		}
		ctx.disableScissor();
		if (group.equals(School.LIGHTNING.name()) && !Skills.lightningOpen(ClientState::level)) {
			String lock = "Заблокировано: мастерство любой другой школы должно быть 5 ур.";
			ctx.fill(x0 + 2, treeTop, x0 + pw - 2, treeTop + 14, 0xDD400000);
			ctx.drawCenteredTextWithShadow(textRenderer, lock, x0 + pw / 2, treeTop + 3, 0xFFFF9090);
		}
		if (maxRow > 2) ctx.drawText(textRenderer, "колёсико мыши — прокрутка", x0 + pw - 6 - textRenderer.getWidth("колёсико мыши — прокрутка"), treeBottom - 10, 0xFF666677, false);

		// панель описания
		int iy = y0 + ph - 62;
		ctx.fill(x0 + 4, iy, x0 + pw - 4, y0 + ph - 4, 0xFF0E0E18);
		ctx.drawBorder(x0 + 4, iy, pw - 8, 58, 0xFF33334A);
		if (selected == null) {
			ctx.drawText(textRenderer, "Выберите навык, чтобы увидеть описание и изучить его.", x0 + 10, iy + 8, 0xFF9999AA, true);
			ctx.drawText(textRenderer, "Очки даются за убийство мобов. Ур.4 заклинаний требует мощный посох.", x0 + 10, iy + 22, 0xFF77778A, true);
		} else {
			Skill s = selected;
			int lv = ClientState.level(s.id());
			ctx.drawText(textRenderer, s.name() + "  —  ур. " + lv + "/" + s.max(), x0 + 10, iy + 6, gc, true);
			int textW = pw - 190;
			int yy = iy + 18;
			for (OrderedText line : textRenderer.wrapLines(Text.literal(s.desc()), textW)) {
				if (yy > iy + 46) break;
				ctx.drawText(textRenderer, line, x0 + 10, yy, 0xFFCCCCDD, true);
				yy += 10;
			}
			if (s.spell() != null) {
				ctx.drawText(textRenderer, "Мана " + s.spell().mana() + " · перезарядка " + (s.spell().cooldown() / 20.0) + " с",
						x0 + 10, iy + 46, 0xFF8FB5FF, true);
			}
			// кнопка «изучить»
			boolean unlocked = s.parent() == null || ClientState.level(s.parent()) > 0;
			final String sid = s.id();
			int bx = x0 + pw - 170, by = iy + 6;
			if (lv >= s.max()) {
				btn(ctx, bx, by, 160, 16, "Максимум", 0xFF999999, 0xFF22222C, mx, my, null);
			} else if (!unlocked) {
				btn(ctx, bx, by, 160, 16, "Сначала: " + Skills.BY_ID.get(s.parent()).name(), 0xFFFF8888, 0xFF2C1A1A, mx, my, null);
			} else {
				int price = s.priceFor(lv);
				boolean ok = ClientState.points >= price;
				btn(ctx, bx, by, 160, 16, (lv == 0 ? "Изучить" : "Улучшить") + " (" + price + " очк.)",
						ok ? 0xFFFFFFFF : 0xFF999999, ok ? 0xFF1F4A2A : 0xFF22222C, mx, my,
						() -> ClientPlayNetworking.send(new ActionPayload("learn", sid, 0)));
			}
			// привязка к слотам
			if (s.spell() != null && lv > 0) {
				ctx.drawText(textRenderer, "Слот:", bx, by + 24, 0xFFBBBBCC, true);
				for (int i = 0; i < 8; i++) {
					final int slot = i;
					boolean bound = ClientState.slots[i].equals(sid);
					String k = ArcanumClient.CAST[i].getBoundKeyLocalizedText().getString();
					btn(ctx, bx + 34 + i * 16, by + 20, 15, 16, k, bound ? 0xFFFFFFFF : 0xFFAAAAAA,
							bound ? 0xFF2A4A7A : 0xFF22222C, mx, my,
							() -> ClientPlayNetworking.send(new ActionPayload("bind", bound ? "" : sid, slot)));
				}
			}
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		// обход в обратном порядке: верхние кнопки приоритетнее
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
	public boolean mouseScrolled(double mx, double my, double hAmount, double vAmount) {
		scroll -= (int) (vAmount * 24);
		if (scroll < 0) scroll = 0;
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (ArcanumClient.OPEN.matchesKey(keyCode, scanCode)) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
}
