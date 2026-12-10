package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.mob.StoneMinerEntity;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class StoneMinerRenderer extends BipedEntityRenderer<StoneMinerEntity, BipedEntityModel<StoneMinerEntity>> {
	private static final Identifier TEX = Arcanum.id("textures/entity/stone_miner.png");

	public StoneMinerRenderer(EntityRendererFactory.Context ctx) {
		super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.6f);
	}

	@Override
	protected void scale(StoneMinerEntity e, MatrixStack m, float amount) {
		m.scale(1.15f, 1.15f, 1.15f);
	}

	@Override
	public Identifier getTexture(StoneMinerEntity e) { return TEX; }
}
