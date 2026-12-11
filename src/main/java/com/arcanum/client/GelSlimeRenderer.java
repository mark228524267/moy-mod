package com.arcanum.client;

import com.arcanum.Arcanum;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.SlimeEntityRenderer;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.util.Identifier;

public class GelSlimeRenderer extends SlimeEntityRenderer {
	private static final Identifier TEX = Arcanum.id("textures/entity/gel_slime.png");

	public GelSlimeRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

	@Override
	public Identifier getTexture(SlimeEntity e) { return TEX; }
}
