package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.world.Cities;
import com.arcanum.world.ContinentTerrain;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Пергаментная карта материков. Колесо мыши — масштаб (к курсору), ЛКМ + перетаскивание — сдвиг.
 * Сама карта увеличивается, а значки и названия городов остаются того же размера.
 */
public class MapScreen extends Screen {
	private static final Identifier TEX = Arcanum.id("textures/gui/continent_map.png");
	private static final int BROWN = 0xFF5A381A;
	private static final double MAX_ZOOM = 24.0;

	/** Масштаб и положение запоминаем, пока открыта игра. */
	private static double zoom = 1.0;
	private static double offX = Double.NaN, offY = Double.NaN;

	public MapScreen() { super(Text.literal("Карта")); }

	@Override public boolean shouldPause() { return false; }

	private int mapSize() { return Math.min(width, height) - 24; }

	/** Размер всей карты на экране в пикселях. */
	private double full() { return mapSize() * zoom; }

	private void clampOffset() {
		int s = mapSize();
		double f = full();
		double vx = (width - s) / 2.0, vy = (height - s) / 2.0;
		if (Double.isNaN(offX) || zoom <= 1.0001) { offX = vx; offY = vy; return; }
		offX = Math.min(vx, Math.max(vx + s - f, offX));
		offY = Math.min(vy, Math.max(vy + s - f, offY));
	}

	private double wx2sx(double wx) { return offX + (wx + ContinentTerrain.MAP_HALF) / (2.0 * ContinentTerrain.MAP_HALF) * full(); }

	private double wz2sy(double wz) { return offY + (wz + ContinentTerrain.MAP_HALF) / (2.0 * ContinentTerrain.MAP_HALF) * full(); }

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		clampOffset();
		double old = zoom;
		zoom = Math.max(1.0, Math.min(MAX_ZOOM, zoom * (verticalAmount > 0 ? 1.25 : 0.8)));
		if (zoom != old) {
			// точка под курсором остаётся на месте
			double k = zoom / old;
			offX = mouseX - (mouseX - offX) * k;
			offY = mouseY - (mouseY - offY) * k;
			clampOffset();
		}
		return true;
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (button == 0 && zoom > 1.0001) {
			offX += deltaX;
			offY += deltaY;
			clampOffset();
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	private static boolean visible(int x, int y, int x1, int y1, int x2, int y2) { return x >= x1 - 40 && x <= x2 + 40 && y >= y1 - 40 && y <= y2 + 40; }

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		clampOffset();
		ctx.fill(0, 0, width, height, 0xB0000000);
		int s = mapSize();
		int vx1 = (width - s) / 2, vy1 = (height - s) / 2, vx2 = vx1 + s, vy2 = vy1 + s;
		ctx.enableScissor(vx1, vy1, vx2, vy2);
		int fs = (int) Math.round(full());
		ctx.drawTexture(TEX, (int) Math.round(offX), (int) Math.round(offY), fs, fs, 0f, 0f, 768, 768, 768, 768);

		// дороги (шаг по экрану ~3 пикселя, поэтому линия остаётся сплошной при любом масштабе)
		for (double[][] pl : com.arcanum.world.Roads.LINES) {
			for (int k = 0; k + 1 < pl.length; k++) {
				double ax = wx2sx(pl[k][0]), ay = wz2sy(pl[k][1]), bx = wx2sx(pl[k + 1][0]), by = wz2sy(pl[k + 1][1]);
				if (Math.max(ax, bx) < vx1 || Math.min(ax, bx) > vx2 || Math.max(ay, by) < vy1 || Math.min(ay, by) > vy2) continue;
				int steps = Math.max(1, Math.min(2000, (int) (Math.hypot(bx - ax, by - ay) / 3.0)));
				for (int q = 0; q <= steps; q++) {
					double t = q / (double) steps;
					int rx = (int) (ax + (bx - ax) * t), ry = (int) (ay + (by - ay) * t);
					ctx.fill(rx, ry, rx + 1, ry + 1, 0xFF7A4A22);
				}
			}
		}
		String hover = null;
		for (int i = 0; i < Cities.COUNT; i++) {
			int cx = (int) wx2sx(Cities.CITY[i][0]), cy = (int) wz2sy(Cities.CITY[i][1]);
			if (visible(cx, cy, vx1, vy1, vx2, vy2)) {
				ctx.fill(cx - 4, cy - 4, cx + 4, cy + 4, BROWN);
				ctx.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFD9B36A);
				ctx.fill(cx - 2, cy - 6, cx - 1, cy - 4, BROWN);
				ctx.fill(cx + 1, cy - 6, cx + 2, cy - 4, BROWN);
				ctx.drawText(textRenderer, Cities.NAME[i], cx - textRenderer.getWidth(Cities.NAME[i]) / 2, cy + 7, BROWN, false);
				if (Math.abs(mx - cx) < 8 && Math.abs(my - cy) < 8) hover = Cities.NAME[i];
			}
			int gx = (int) wx2sx(Cities.GATE[i][0]), gy = (int) wz2sy(Cities.GATE[i][1]);
			if (visible(gx, gy, vx1, vy1, vx2, vy2)) {
				ctx.fill(gx - 1, gy - 4, gx + 1, gy + 4, 0xFF7A1A1A);
				ctx.fill(gx - 4, gy - 1, gx + 4, gy + 1, 0xFF7A1A1A);
				if (Math.abs(mx - gx) < 6 && Math.abs(my - gy) < 6) hover = "Подземелье: " + Cities.DUNGEON[i] + " (100 этажей)";
			}
		}
		if (client != null && client.player != null) {
			int px = (int) wx2sx(client.player.getX()), py = (int) wz2sy(client.player.getZ());
			if (visible(px, py, vx1, vy1, vx2, vy2)) {
				boolean blink = client.world != null && (client.world.getTime() / 8) % 2 == 0;
				ctx.fill(px - 3, py - 3, px + 3, py + 3, blink ? 0xFFD02020 : 0xFFFFFFFF);
				ctx.drawBorder(px - 4, py - 4, 8, 8, BROWN);
				ctx.drawText(textRenderer, "Вы здесь", px + 7, py - 4, 0xFF8A1010, false);
			}
		}
		ctx.disableScissor();
		ctx.drawText(textRenderer, "■ город   + вход в подземелье   ··· дорога", vx1 + 16, vy2 - 22, BROWN, false);
		ctx.drawText(textRenderer, "Колесо мыши — масштаб, ЛКМ — двигать карту (x" + String.format("%.1f", zoom) + ")", vx1 + 16, vy1 + 8, BROWN, false);
		if (hover != null) ctx.drawTooltip(textRenderer, Text.literal(hover), mx, my);
	}
}
