package com.arcanum.client;

import com.arcanum.Arcanum;
import com.arcanum.mob.DungeonMob;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PigEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Адская гончая: четвероногая модель с огненной текстурой. */
public class HellhoundRenderer extends MobEntityRenderer<DungeonMob, PigEntityModel<DungeonMob>> {
	private static final Identifier TEX = Arcanum.id("textures/entity/hellhound.png");

	public HellhoundRenderer(EntityRendererFactory.Context ctx) {
		super(ctx, new PigEntityModel<>(ctx.getPart(EntityModelLayers.PIG)), 0.5f);
	}

	@Override
	protected void scale(DungeonMob e, MatrixStack m, float amount) { m.scale(1.15f, 1.15f, 1.35f); }

	@Override
	public Identifier getTexture(DungeonMob e) { return TEX; }
}
