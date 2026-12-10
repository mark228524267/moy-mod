package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.mob.MineWraithEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.util.Identifier;

/** Призрак шахтёра: полупрозрачный. */
public class MineWraithRenderer extends BipedEntityRenderer<MineWraithEntity, BipedEntityModel<MineWraithEntity>> {
	private static final Identifier TEX = Arcanum.id("textures/entity/mine_wraith.png");

	public MineWraithRenderer(EntityRendererFactory.Context ctx) {
		super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.3f);
	}

	@Override
	protected RenderLayer getRenderLayer(MineWraithEntity e, boolean showBody, boolean translucent, boolean showOutline) {
		return RenderLayer.getEntityTranslucent(TEX);
	}

	@Override
	public Identifier getTexture(MineWraithEntity e) { return TEX; }
}
