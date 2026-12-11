package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.mob.CrystalSpiderEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.SpiderEntityRenderer;
import net.minecraft.util.Identifier;

public class CrystalSpiderRenderer extends SpiderEntityRenderer<CrystalSpiderEntity> {
	private static final Identifier TEX = Arcanum.id("textures/entity/crystal_spider.png");

	public CrystalSpiderRenderer(EntityRendererFactory.Context ctx) {
		super(ctx);
	}

	@Override
	public Identifier getTexture(CrystalSpiderEntity e) { return TEX; }
}
