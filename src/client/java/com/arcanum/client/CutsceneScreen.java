package com.arcanum.client;

import com.arcanum.magic.Fx;
import com.arcanum.magic.MagicManager;
import com.arcanum.magic.Spell;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Катсцена первого каста: камера облетает героя, нарастают частицы,
 * вспышка в момент каста (тик 62) и титры с названием заклинания.
 */
public class CutsceneScreen extends Screen {
	private static final int LEN = MagicManager.CUTSCENE_LEN;
	private static final int CAST = MagicManager.CUTSCENE_CAST_AT;

	private final Spell spell;
	private int t = 0;
	private ArmorStandEntity cam;
	private boolean prevHud;
	private Vec3d center = Vec3d.ZERO;
	private float baseYaw;

	public CutsceneScreen(Spell spell) {
		super(Text.literal(spell.name()));
		this.spell = spell;
	}

	@Override public boolean shouldPause() { return false; }
	@Override public boolean shouldCloseOnEsc() { return true; }

	@Override
	protected void init() {
		if (cam != null || client == null || client.player == null || client.world == null) return;
		var pl = client.player;
		center = pl.getPos().add(0, 1.0, 0);
		baseYaw = pl.getYaw();
		cam = new ArmorStandEntity(client.world, pl.getX(), pl.getY(), pl.getZ());
		place(true);
		client.setCameraEntity(cam);
		prevHud = client.options.hudHidden;
		client.options.hudHidden = true;
		snd("block.end_portal.spawn", 0.5f, 1.6f);
	}

	@Override
	public void removed() {
		if (cam != null && client != null) {
			client.setCameraEntity(client.player);
			client.options.hudHidden = prevHud;
		}
		cam = null;
	}

	private static double lerp(double a, double b, double k) { return a + (b - a) * k; }
	private static double ease(double k) { return k * k * (3 - 2 * k); }

	private void snd(String path, float vol, float pitch) {
		SoundEvent e = Fx.snd(path);
		if (e != null && client != null && client.world != null) {
			client.world.playSound(center.x, center.y, center.z, e, SoundCategory.PLAYERS, vol, pitch, false);
		}
	}

	private void place(boolean first) {
		double r, ang, h;
		if (t < 30) {
			double k = ease(t / 30.0);
			r = lerp(4.5, 3.2, k); ang = lerp(0, 150, k); h = lerp(0.3, 1.4, k);
		} else if (t < CAST) {
			double k = (t - 30) / (double) (CAST - 30);
			r = lerp(3.2, 2.4, k); ang = lerp(150, 200, k); h = lerp(1.4, 1.9, k);
		} else {
			double k = ease(Math.min(1, (t - CAST) / (double) (LEN - CAST)));
			r = lerp(2.4, 6.0, k); ang = lerp(200, 260, k); h = lerp(1.9, 2.6, k);
		}
		double yr = Math.toRadians(baseYaw + ang);
		Vec3d desired = center.add(-Math.sin(yr) * r, h, Math.cos(yr) * r);
		// не уходить за стены
		Vec3d from = center.add(0, 0.6, 0);
		BlockHitResult hit = client.world.raycast(new RaycastContext(from, desired, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, client.player));
		if (hit.getType() != HitResult.Type.MISS) desired = from.add(hit.getPos().subtract(from).multiply(0.85));

		Vec3d look = center.add(0, 0.5, 0);
		double dx = look.x - desired.x, dy = look.y - desired.y, dz = look.z - desired.z;
		float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		double eyeOff = cam.getEyeY() - cam.getY();
		if (first) {
			cam.refreshPositionAndAngles(desired.x, desired.y - eyeOff, desired.z, yaw, pitch);
			cam.prevYaw = yaw;
			cam.prevPitch = pitch;
		} else {
			cam.prevX = cam.getX();
			cam.prevY = cam.getY();
			cam.prevZ = cam.getZ();
			cam.prevYaw = cam.getYaw();
			cam.prevPitch = cam.getPitch();
			cam.setPosition(desired.x, desired.y - eyeOff, desired.z);
			cam.setYaw(cam.prevYaw + MathHelper.wrapDegrees(yaw - cam.prevYaw));
			cam.setPitch(pitch);
		}
	}

	@Override
	public void tick() {
		if (client == null || client.player == null || client.world == null || cam == null) {
			close();
			return;
		}
		t++;
		place(false);

		ParticleEffect pe = spell.school().particle();
		DustParticleEffect dust = Fx.dust(spell.school().color, 1.3f);
		var w = client.world;
		Vec3d c = center;
		if (t < CAST) {
			double grow = Math.min(1.0, t / (double) CAST);
			for (int i = 0; i < 3; i++) {
				double a = t * 0.35 + i * 2.1;
				double rr = 1.5 - 0.9 * grow;
				double y = c.y - 0.9 + ((t * 3 + i * 17) % 60) / 60.0 * 2.4;
				w.addParticle(pe, c.x + Math.cos(a) * rr, y, c.z + Math.sin(a) * rr, 0, 0.04, 0);
				w.addParticle(dust, c.x + Math.cos(a + 3.14) * rr, y, c.z + Math.sin(a + 3.14) * rr, 0, 0.04, 0);
			}
		}
		if (t == CAST - 2) {
			for (int i = 0; i < 90; i++) {
				double a = w.random.nextDouble() * Math.PI * 2, up = w.random.nextDouble() * 0.5 - 0.1;
				double sp = 0.25 + w.random.nextDouble() * 0.3;
				w.addParticle(i % 2 == 0 ? pe : dust, c.x, c.y, c.z, Math.cos(a) * sp, up, Math.sin(a) * sp);
			}
		}
		if (t == 25) snd("block.beacon.activate", 1.0f, 0.8f);
		if (t == 45) snd("entity.illusioner.prepare_mirror", 1.0f, 1.0f);
		if (t == CAST - 2) snd("entity.lightning_bolt.thunder", 0.5f, 1.5f);
		if (t >= LEN) close();
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		int w = width, h = height;
		float ft = t + delta;
		int bar = (int) (h * 0.11 * Math.min(1.0, ft / 12.0));
		if (ft > LEN - 10) bar = (int) (bar * Math.max(0, (LEN - ft) / 10.0));
		ctx.fill(0, 0, w, bar, 0xFF000000);
		ctx.fill(0, h - bar, w, h, 0xFF000000);

		// вспышка
		float f = 1f - Math.abs(ft - CAST) / 9f;
		if (f > 0) {
			int al = (int) (Math.min(1f, f) * 210);
			if (al > 4) ctx.fill(0, 0, w, h, (al << 24) | (spell.school().color & 0xFFFFFF) | 0x303030);
		}

		// титры
		if (ft > CAST) {
			float a = Math.min(1f, (ft - CAST) / 8f);
			if (ft > LEN - 12) a *= Math.max(0f, (LEN - ft) / 12f);
			int al = (int) (a * 255);
			if (al > 4) {
				int col = (al << 24) | (spell.school().color & 0xFFFFFF);
				ctx.getMatrices().push();
				ctx.getMatrices().translate(w / 2f, h * 0.74f, 0f);
				ctx.getMatrices().scale(2.5f, 2.5f, 1f);
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(spell.name()), 0, 0, col);
				ctx.getMatrices().pop();
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Школа: " + spell.school().ru), w / 2, (int) (h * 0.74f) + 28, (al << 24) | 0xDDDDDD);
			}
		}
		if (bar > 6) ctx.drawText(textRenderer, "Esc — пропустить", w - 90, h - bar + 4, 0xFF888888, false);
	}
}
