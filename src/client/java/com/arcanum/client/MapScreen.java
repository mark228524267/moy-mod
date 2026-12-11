package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.world.Cities;
import com.arcanum.world.ContinentTerrain;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Пергаментная карта материка: города, входы в подземелья и положение игрока. */
public class MapScreen extends Screen {
	private static final Identifier TEX = Arcanum.id("textures/gui/continent_map.png");
	private static final int BROWN = 0xFF5A381A;

	public MapScreen() { super(Text.literal("Карта")); }

	@Override public boolean shouldPause() { return false; }

	private int sx(int s, int x0, double wx) { return x0 + (int) ((wx + ContinentTerrain.MAP_HALF) / (2.0 * ContinentTerrain.MAP_HALF) * s); }

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		ctx.fill(0, 0, width, height, 0xB0000000);
		int s = Math.min(width, height) - 24;
		int x0 = (width - s) / 2, y0 = (height - s) / 2;
		ctx.drawTexture(TEX, x0, y0, s, s, 0f, 0f, 512, 512, 512, 512);

		// дороги
		for (double[][] pl : com.arcanum.world.Roads.LINES) {
			for (int k = 0; k + 1 < pl.length; k++) {
				double ax = pl[k][0], az = pl[k][1], bx = pl[k + 1][0], bz = pl[k + 1][1];
				int steps = Math.max(1, (int) (Math.hypot(bx - ax, bz - az) / 40));
				for (int q = 0; q <= steps; q++) {
					double t = q / (double) steps;
					int rx = sx(s, x0, ax + (bx - ax) * t), ry = sx(s, y0, az + (bz - az) * t);
					ctx.fill(rx, ry, rx + 1, ry + 1, 0xFF7A4A22);
				}
			}
		}
		String hover = null;
		for (int i = 0; i < Cities.COUNT; i++) {
			int cx = sx(s, x0, Cities.CITY[i][0]), cy = sx(s, y0, Cities.CITY[i][1]);
			ctx.fill(cx - 4, cy - 4, cx + 4, cy + 4, BROWN);
			ctx.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFD9B36A);
			ctx.fill(cx - 2, cy - 6, cx - 1, cy - 4, BROWN);
			ctx.fill(cx + 1, cy - 6, cx + 2, cy - 4, BROWN);
			ctx.drawText(textRenderer, Cities.NAME[i], cx - textRenderer.getWidth(Cities.NAME[i]) / 2, cy + 7, BROWN, false);
			int gx = sx(s, x0, Cities.GATE[i][0]), gy = sx(s, y0, Cities.GATE[i][1]);
			ctx.fill(gx - 1, gy - 4, gx + 1, gy + 4, 0xFF7A1A1A);
			ctx.fill(gx - 4, gy - 1, gx + 4, gy + 1, 0xFF7A1A1A);
			if (Math.abs(mx - gx) < 6 && Math.abs(my - gy) < 6) hover = "Подземелье: " + Cities.DUNGEON[i] + " (100 этажей)";
			if (Math.abs(mx - cx) < 8 && Math.abs(my - cy) < 8) hover = Cities.NAME[i];
		}
		if (client != null && client.player != null) {
			int px = sx(s, x0, client.player.getX()), py = sx(s, y0, client.player.getZ());
			boolean blink = client.world != null && (client.world.getTime() / 8) % 2 == 0;
			ctx.fill(px - 3, py - 3, px + 3, py + 3, blink ? 0xFFD02020 : 0xFFFFFFFF);
			ctx.drawBorder(px - 4, py - 4, 8, 8, BROWN);
			ctx.drawText(textRenderer, "Вы здесь", px + 7, py - 4, 0xFF8A1010, false);
		}
		ctx.drawText(textRenderer, "■ город   + вход в подземелье   ··· дорога", x0 + 16, y0 + s - 22, BROWN, false);
		if (hover != null) ctx.drawTooltip(textRenderer, Text.literal(hover), mx, my);
	}
}
