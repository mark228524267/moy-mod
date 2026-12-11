package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.mob.TarantulaEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.SpiderEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class TarantulaRenderer extends SpiderEntityRenderer<TarantulaEntity> {
	private static final Identifier TEX = Arcanum.id("textures/entity/tarantula.png");

	public TarantulaRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

	@Override
	protected void scale(TarantulaEntity e, MatrixStack m, float amount) { m.scale(1.5f, 1.5f, 1.5f); }

	@Override
	public Identifier getTexture(TarantulaEntity e) { return TEX; }
}
