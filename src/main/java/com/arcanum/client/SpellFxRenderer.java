package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.magic.SpellFxEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Рисует эффекты заклинаний: светящиеся шары, струи воды, молнии, лучи, магические круги и ударные волны. */
public class SpellFxRenderer extends EntityRenderer<SpellFxEntity> {
	private static final Identifier T_ORB = Arcanum.id("textures/fx/orb.png");
	private static final Identifier T_BEAM = Arcanum.id("textures/fx/beam.png");
	private static final Identifier T_STREAM = Arcanum.id("textures/fx/stream.png");
	private static final Identifier T_BOLT = Arcanum.id("textures/fx/bolt.png");
	private static final Identifier T_OUT = Arcanum.id("textures/fx/circle_outer.png");
	private static final Identifier T_IN = Arcanum.id("textures/fx/circle_inner.png");
	private static final Identifier T_PET = Arcanum.id("textures/fx/circle_petals.png");
	private static final Identifier T_RING = Arcanum.id("textures/fx/ring.png");
	private static final int FULL_LIGHT = 0xF000F0;

	public SpellFxRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

	@Override public Identifier getTexture(SpellFxEntity e) { return T_ORB; }

	@Override
	public boolean shouldRender(SpellFxEntity e, Frustum frustum, double x, double y, double z) { return true; }

	@Override
	public void render(SpellFxEntity e, float yaw, float td, MatrixStack m, VertexConsumerProvider vp, int light) {
		float t = e.fxAge + td;
		int life = Math.max(1, e.life());
		float prog = Math.min(1f, t / life);
		float fade = Math.min(1f, t / 2.5f) * Math.min(1f, Math.max(0f, (life - t) / 4f));
		if (fade <= 0.01f) return;
		switch (e.kind()) {
			case SpellFxEntity.ORB -> orb(e, t, prog, fade, m, vp);
			case SpellFxEntity.STREAM, SpellFxEntity.BEAM -> ray(e, t, fade, td, m, vp);
			case SpellFxEntity.CIRCLE -> circle(e, t, fade, m, vp);
			case SpellFxEntity.SHOCK -> shock(e, prog, fade, m, vp);
			default -> { }
		}
	}

	private void orb(SpellFxEntity e, float t, float prog, float fade, MatrixStack m, VertexConsumerProvider vp) {
		VertexConsumer vc = vp.getBuffer(RenderLayer.getEyes(T_ORB));
		int col = e.color(), style = e.style();
		float size = e.size();
		if (style == 3) { // вспышка взрыва: быстро растёт и гаснет
			size *= 0.35f + prog * 1.15f;
			fade *= (1f - prog);
		}
		float pulse = 1f + 0.08f * (float) Math.sin(t * 0.7f);
		m.push();
		m.multiply(MinecraftClient.getInstance().gameRenderer.getCamera().getRotation());
		m.push();
		m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(t * 9f));
		quadXY(vc, m, size * 1.9f * pulse, col, 0.55f * fade);
		m.pop();
		if (style == 1) { // огонь: ещё два вращающихся «языка» разных оттенков
			m.push();
			m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-t * 17f));
			quadXY(vc, m, size * 1.5f * pulse, mix(col, 0xFFE070, 0.5f), 0.5f * fade);
			m.pop();
			m.push();
			m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(t * 23f + 40f));
			quadXY(vc, m, size * 1.2f * pulse, mix(col, 0xFF2000, 0.4f), 0.45f * fade);
			m.pop();
		}
		quadXY(vc, m, size * pulse, mix(col, 0xFFFFFF, 0.45f), 0.95f * fade);
		quadXY(vc, m, size * 0.5f, 0xFFFFFF, fade);
		m.pop();
	}

	private void ray(SpellFxEntity e, float t, float fade, float td, MatrixStack m, VertexConsumerProvider vp) {
		Identifier tex = e.style() == 1 ? T_STREAM : e.style() == 2 ? T_BOLT : T_BEAM;
		VertexConsumer vc = vp.getBuffer(RenderLayer.getEyes(tex));
		Vec3d v = e.vec();
		double len = v.length();
		if (len < 1.0E-3) return;
		Vec3d dir = v.multiply(1.0 / len);
		Vec3d a = e.kind() == SpellFxEntity.STREAM ? v.multiply(-0.5) : Vec3d.ZERO;
		Vec3d b = a.add(v);
		Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
		Vec3d to = cam.subtract(e.getLerpedPos(td).add(a.add(b).multiply(0.5)));
		Vec3d side = dir.crossProduct(to);
		if (side.lengthSquared() < 1.0E-6) side = dir.crossProduct(new Vec3d(0, 1, 0));
		if (side.lengthSquared() < 1.0E-6) side = new Vec3d(1, 0, 0);
		side = side.normalize();
		float w = e.size(), flick = 1f + 0.1f * (float) Math.sin(t * 2.3f);
		boolean flip = e.style() == 2 && ((int) (t / 2f)) % 2 == 0;
		int col = e.color();
		rayQuad(vc, m, a, b, side, w * 1.6f * flick, col, 0.5f * fade, flip);
		rayQuad(vc, m, a, b, side, w * 0.7f, mix(col, 0xFFFFFF, 0.6f), fade, flip);
	}

	private static void rayQuad(VertexConsumer vc, MatrixStack m, Vec3d a, Vec3d b, Vec3d side, float w, int col, float alpha, boolean flip) {
		float[] p = {
				(float) (a.x - side.x * w), (float) (a.y - side.y * w), (float) (a.z - side.z * w),
				(float) (b.x - side.x * w), (float) (b.y - side.y * w), (float) (b.z - side.z * w),
				(float) (b.x + side.x * w), (float) (b.y + side.y * w), (float) (b.z + side.z * w),
				(float) (a.x + side.x * w), (float) (a.y + side.y * w), (float) (a.z + side.z * w)};
		float u0 = flip ? 1f : 0f, u1 = flip ? 0f : 1f;
		quad(vc, m.peek().getPositionMatrix(), p, col, alpha, u0, u1);
	}

	private void circle(SpellFxEntity e, float t, float fade, MatrixStack m, VertexConsumerProvider vp) {
		Vec3d n = e.vec();
		if (n.lengthSquared() < 1.0E-6) n = new Vec3d(0, 1, 0);
		n = n.normalize();
		float grow = ease(Math.min(1f, t / 6f));
		float r = e.size() * (0.5f + 0.5f * grow);
		int col = e.color();
		m.push();
		m.multiply(new Quaternionf().rotationTo(0f, 1f, 0f, (float) n.x, (float) n.y, (float) n.z));
		layerXZ(vp.getBuffer(RenderLayer.getEyes(T_OUT)), m, r, t * 3f, 0f, col, 0.95f * fade);
		layerXZ(vp.getBuffer(RenderLayer.getEyes(T_IN)), m, r * 0.8f, -t * 5f, 0.012f, mix(col, 0xFFFFFF, 0.25f), 0.9f * fade);
		layerXZ(vp.getBuffer(RenderLayer.getEyes(T_PET)), m, r * 0.5f, t * 8f, 0.024f, mix(col, 0xFFFFFF, 0.5f), 0.95f * fade);
		m.pop();
	}

	private void shock(SpellFxEntity e, float prog, float fade, MatrixStack m, VertexConsumerProvider vp) {
		Vec3d n = e.vec();
		if (n.lengthSquared() < 1.0E-6) n = new Vec3d(0, 1, 0);
		n = n.normalize();
		float r = e.size() * (0.25f + 0.75f * ease(prog));
		m.push();
		m.multiply(new Quaternionf().rotationTo(0f, 1f, 0f, (float) n.x, (float) n.y, (float) n.z));
		layerXZ(vp.getBuffer(RenderLayer.getEyes(T_RING)), m, r, 0f, 0f, e.color(), 0.9f * fade * (1f - prog));
		m.pop();
	}

	private static void layerXZ(VertexConsumer vc, MatrixStack m, float h, float deg, float y, int col, float alpha) {
		m.push();
		m.translate(0, y, 0);
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(deg));
		float[] p = {-h, 0, -h, h, 0, -h, h, 0, h, -h, 0, h};
		quad(vc, m.peek().getPositionMatrix(), p, col, alpha, 0f, 1f);
		m.pop();
	}

	private static void quadXY(VertexConsumer vc, MatrixStack m, float h, int col, float alpha) {
		float[] p = {-h, -h, 0, h, -h, 0, h, h, 0, -h, h, 0};
		quad(vc, m.peek().getPositionMatrix(), p, col, alpha, 0f, 1f);
	}

	/** Двусторонний четырёхугольник: углы p[0..11] по порядку, текстура от u0 к u1 и по вертикали 0..1. */
	private static void quad(VertexConsumer vc, Matrix4f mat, float[] p, int col, float alpha, float u0, float u1) {
		int r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255, a = Math.max(0, Math.min(255, (int) (alpha * 255f)));
		float[] us = {u0, u1, u1, u0}, vs = {0f, 0f, 1f, 1f};
		for (int i = 0; i < 4; i++) vert(vc, mat, p, i, r, g, b, a, us[i], vs[i]);
		for (int i = 3; i >= 0; i--) vert(vc, mat, p, i, r, g, b, a, us[i], vs[i]);
	}

	private static void vert(VertexConsumer vc, Matrix4f mat, float[] p, int i, int r, int g, int b, int a, float u, float v) {
		vc.vertex(mat, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).color(r, g, b, a).texture(u, v)
				.overlay(OverlayTexture.DEFAULT_UV).light(FULL_LIGHT).normal(0f, 1f, 0f);
	}

	private static float ease(float x) { float k = 1f - x; return 1f - k * k * k; }

	private static int mix(int c, int to, float k) {
		int r = (int) (((c >> 16) & 255) * (1 - k) + ((to >> 16) & 255) * k);
		int g = (int) (((c >> 8) & 255) * (1 - k) + ((to >> 8) & 255) * k);
		int b = (int) ((c & 255) * (1 - k) + (to & 255) * k);
		return (r << 16) | (g << 8) | b;
	}
}
