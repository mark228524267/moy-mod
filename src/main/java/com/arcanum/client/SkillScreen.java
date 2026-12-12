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
		int pw = Math.min(width - 16, 640), ph = Math.min(height - 16, 340);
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
				panX = 0;
				panY = 0;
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

		if (!group.equals(Skills.STATS)) {
			drawRadial(ctx, list, x0, pw, mx, my, gc);
		} else {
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
		}
		ctx.disableScissor();
		if (group.equals(School.CIRCLE.name()) && !Skills.circleOpen(ClientState::level)) {
			String lock = "Заблокировано: изучите все 50 заклинаний любой одной школы";
			ctx.fill(x0 + 2, treeTop, x0 + pw - 2, treeTop + 14, 0xDD400000);
			ctx.drawCenteredTextWithShadow(textRenderer, lock, x0 + pw / 2, treeTop + 3, 0xFFFF9090);
		}
		if (group.equals(School.LIGHTNING.name()) && !Skills.lightningOpen(ClientState::level)) {
			String lock = "Заблокировано: мастерство любой другой школы должно быть 5 ур.";
			ctx.fill(x0 + 2, treeTop, x0 + pw - 2, treeTop + 14, 0xDD400000);
			ctx.drawCenteredTextWithShadow(textRenderer, lock, x0 + pw / 2, treeTop + 3, 0xFFFF9090);
		}
		String hint = group.equals(Skills.STATS) ? "колёсико — прокрутка" : "колёсико — масштаб, ЛКМ-перетаскивание — сдвиг";
		ctx.drawText(textRenderer, hint, x0 + pw - 6 - textRenderer.getWidth(hint), treeBottom - 10, 0xFF666677, false);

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
				for (int i = 0; i < 4; i++) {
					final int slot = i;
					boolean bound = ClientState.slots[i].equals(sid);
					String k = ArcanumClient.CAST[i].getBoundKeyLocalizedText().getString();
					btn(ctx, bx + 34 + i * 30, by + 20, 28, 16, k, bound ? 0xFFFFFFFF : 0xFFAAAAAA,
							bound ? 0xFF2A4A7A : 0xFF22222C, mx, my,
							() -> ClientPlayNetworking.send(new ActionPayload("bind", bound ? "" : sid, slot)));
				}
			}
		}
	}

	private double zoom = 0.85, panX = 0, panY = 0;

	/** Координаты узла в «мире» дерева (корень в центре): пять спиралей-ветвей по кругу, ряды — кольца. */
	private static double[] radialWorld(Skill s) {
		if (s.col() >= 5) return new double[]{0, 34};                      // мастерство школы — под центром
		if (s.row() == 0 && s.col() == 0) return new double[]{0, 0};        // стартовое заклинание — в центре
		double a = Math.toRadians(-90 + s.col() * 72.0 + s.row() * 3.0);
		double r = 50 + s.row() * 36.0;
		return new double[]{Math.cos(a) * r, Math.sin(a) * r};
	}

	private int[] radialPos(Skill s, int hubX, int hubY) {
		double[] w = radialWorld(s);
		return new int[]{(int) Math.round(hubX + (w[0] + panX) * zoom), (int) Math.round(hubY + (w[1] + panY) * zoom)};
	}

	private static void disc(DrawContext ctx, int cx, int cy, int r, int color) {
		for (int dy = -r; dy <= r; dy++) {
			int w = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5));
			ctx.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, color);
		}
	}

	private static void link(DrawContext ctx, int x1, int y1, int x2, int y2, int color, int thick) {
		int n = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
		for (int i = 0; i <= n; i++) {
			int x = x1 + (x2 - x1) * i / Math.max(1, n), y = y1 + (y2 - y1) * i / Math.max(1, n);
			ctx.fill(x, y, x + thick, y + thick, color);
		}
	}

	/** Дерево заклинаний кругом: в центре стартовое заклинание, пять ветвей расходятся по кольцам-ярусам. Колёсико — масштаб, перетаскивание — сдвиг. */
	private void drawRadial(DrawContext ctx, List<Skill> list, int x0, int pw, int mx, int my, int gc) {
		int hubX = x0 + pw / 2, hubY = (treeTop + treeBottom) / 2;
		int cx = (int) Math.round(hubX + panX * zoom), cy = (int) Math.round(hubY + panY * zoom);
		double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 450.0);
		// кольца-ярусы
		for (int t = 0; t <= 10; t++) {
			double r = (50 + t * 36.0) * zoom;
			int n = (int) Math.max(48, Math.min(900, 3.14 * r));
			int alpha = t % 5 == 0 ? 0x44 : 0x1E;
			for (int i = 0; i < n; i++) {
				double a = i * Math.PI * 2 / n;
				int px = (int) (cx + Math.cos(a) * r), py = (int) (cy + Math.sin(a) * r);
				if (py >= treeTop && py <= treeBottom) ctx.fill(px, py, px + 1, py + 1, (alpha << 24) | 0xAABBFF);
			}
		}
		for (int k = 0; k < 5; k++) {
			double a = Math.toRadians(-90 + k * 72);
			link(ctx, cx, cy, (int) (cx + Math.cos(a) * 420 * zoom), (int) (cy + Math.sin(a) * 420 * zoom), 0x16AABBFF, 1);
		}
		// светящийся центр школы
		int hr = (int) Math.max(8, 15 * zoom);
		for (int k = 3; k >= 1; k--) disc(ctx, cx, cy, hr + k * 3, ((int) (0x14 + 0x0C * pulse) << 24) | (gc & 0x00FFFFFF));
		for (Skill s : list) {
			if (s.parent() == null) continue;
			Skill p = Skills.BY_ID.get(s.parent());
			int[] a = radialPos(p, hubX, hubY), b = radialPos(s, hubX, hubY);
			boolean lit = ClientState.level(p.id()) > 0;
			if (lit) {
				link(ctx, a[0] - 2, a[1] - 2, b[0] - 2, b[1] - 2, (gc & 0x00FFFFFF) | 0x22000000, 5);
				link(ctx, a[0] - 1, a[1] - 1, b[0] - 1, b[1] - 1, (gc & 0x00FFFFFF) | 0x66000000, 3);
			}
			link(ctx, a[0], a[1], b[0], b[1], lit ? gc : 0xFF3A3A4A, 1);
		}
		Skill hover = null;
		int rr = (int) Math.max(5, Math.round(8 * zoom));
		for (Skill s : list) {
			int[] pos = radialPos(s, hubX, hubY);
			int nx = pos[0], ny = pos[1];
			if (ny < treeTop - rr || ny > treeBottom + rr || nx < x0 - rr || nx > x0 + pw + rr) continue;
			int lv = ClientState.level(s.id());
			boolean unlocked = s.parent() == null || ClientState.level(s.parent()) > 0;
			boolean afford = unlocked && lv < s.max() && ClientState.points >= s.priceFor(lv);
			int border = lv > 0 ? gc : unlocked ? 0xFF9A9AB0 : 0xFF3A3A48;
			if (lv > 0) {
				disc(ctx, nx, ny, rr + 5, (gc & 0x00FFFFFF) | 0x1C000000);
				disc(ctx, nx, ny, rr + 3, (gc & 0x00FFFFFF) | 0x44000000);
			}
			disc(ctx, nx, ny, rr + 1, border);
			disc(ctx, nx, ny, rr, lv > 0 ? 0xFF24243C : 0xFF12121A);
			if (zoom >= 0.7) {
				String glyph = s.col() >= 5 ? "★" : s.name().substring(0, 1);
				ctx.drawCenteredTextWithShadow(textRenderer, glyph, nx, ny - 4, lv > 0 ? gc : unlocked ? 0xFFAAAABB : 0xFF55556A);
			} else if (lv > 0) disc(ctx, nx, ny, 2, gc);
			if (lv > 0 && zoom >= 1.1) ctx.drawCenteredTextWithShadow(textRenderer, String.valueOf(lv), nx + rr, ny + rr - 3, 0xFFFFFFFF);
			if (afford) {
				int ga = (int) (0x55 + 0xAA * pulse);
				ctx.drawBorder(nx - rr - 1, ny - rr - 1, 2 * rr + 3, 2 * rr + 3, (ga << 24) | 0x55FF55);
			}
			if (s == selected) ctx.drawBorder(nx - rr - 3, ny - rr - 3, 2 * rr + 7, 2 * rr + 7, 0xFFFFFFFF);
			if (zoom >= 1.5) ctx.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(s.name().replace("Мастерство: ", ""), 80),
					nx, ny + rr + 3, unlocked ? 0xFFDDDDEE : 0xFF666677);
			boolean inside = nx >= x0 + 2 && nx <= x0 + pw - 2 && ny >= treeTop && ny <= treeBottom;
			if (inside && mx >= nx - rr && mx <= nx + rr && my >= ny - rr && my <= ny + rr) hover = s;
			final Skill fs = s;
			if (inside) btns.add(new Btn(nx - rr, ny - rr, 2 * rr + 1, 2 * rr + 1, () -> selected = fs));
		}
		if (hover != null) {
			final Skill hs = hover;
			ctx.drawTooltip(textRenderer, Text.literal(hs.name() + "  " + ClientState.level(hs.id()) + "/" + hs.max()), mx + 8, my - 6);
		}
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (button == 0 && !group.equals(Skills.STATS) && my >= treeTop && my <= treeBottom) {
			panX += dx / zoom;
			panY += dy / zoom;
			panX = Math.max(-420, Math.min(420, panX));
			panY = Math.max(-420, Math.min(420, panY));
			return true;
		}
		return super.mouseDragged(mx, my, button, dx, dy);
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
		if (!group.equals(Skills.STATS)) {
			zoom = Math.max(0.3, Math.min(2.5, zoom * (vAmount > 0 ? 1.15 : 1 / 1.15)));
			return true;
		}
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
