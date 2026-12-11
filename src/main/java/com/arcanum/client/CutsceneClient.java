package com.arcanum.client;

import com.arcanum.magic.MagicManager;
import com.arcanum.magic.Spell;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;

/** Катсцена первого каста: камера облетает героя (см. CameraMixin), чёрные полосы кино и титры; сам каст виден в мире. */
public final class CutsceneClient {
	private static int t = -1;
	private static Spell spell;
	private static Perspective prev = Perspective.FIRST_PERSON;
	private static float baseYaw = 0f;

	public static void start(Spell sp) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (t < 0) prev = mc.options.getPerspective();
		spell = sp;
		t = 0;
		if (mc.player != null) baseYaw = mc.player.getYaw();
		mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
	}

	public static boolean active() { return t >= 0; }

	/** Ход катсцены от 0 до 1 (с долями тика для плавной камеры). */
	public static double progress(float delta) { return Math.max(0.0, Math.min(1.0, (t + delta) / (double) MagicManager.CUTSCENE_LEN)); }

	public static float baseYaw() { return baseYaw; }

	public static void tick(MinecraftClient mc) {
		if (t < 0) return;
		t++;
		mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		if (t > MagicManager.CUTSCENE_LEN) stop(mc);
	}

	public static void stop(MinecraftClient mc) {
		if (t < 0) return;
		t = -1;
		mc.options.setPerspective(prev);
	}

	public static void render(DrawContext ctx) {
		if (t < 0 || spell == null) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		int w = mc.getWindow().getScaledWidth(), h = mc.getWindow().getScaledHeight();
		double in = Math.min(1.0, t / 10.0), out = Math.min(1.0, (MagicManager.CUTSCENE_LEN - t) / 10.0);
		int bar = (int) (h * 0.12 * Math.max(0, Math.min(in, out)));
		ctx.fill(0, 0, w, bar, 0xFF000000);
		ctx.fill(0, h - bar, w, h, 0xFF000000);
		if (t > 8 && t < MagicManager.CUTSCENE_LEN - 8) {
			int col = 0xFF000000 | spell.school().color;
			ctx.drawCenteredTextWithShadow(mc.textRenderer, spell.school().ru, w / 2, h - bar + 4, col);
			ctx.drawCenteredTextWithShadow(mc.textRenderer, spell.name(), w / 2, bar - 12, 0xFFFFFFFF);
		}
		if (t >= MagicManager.CUTSCENE_CAST_AT && t < MagicManager.CUTSCENE_CAST_AT + 3) ctx.fill(0, 0, w, h, 0x55FFFFFF);
	}
}
