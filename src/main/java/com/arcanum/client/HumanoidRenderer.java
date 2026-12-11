package com.arcanum.client;

import com.arcanum.Arcanum;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

/** Один рендерер для всех новых гуманоидов (мобы подземелий, боссы, жители): меняются только текстура и масштаб. */
public class HumanoidRenderer<T extends MobEntity> extends BipedEntityRenderer<T, BipedEntityModel<T>> {
	private final Identifier tex;
	private final float scale;

	private float wide = 1.0f;

	public HumanoidRenderer(EntityRendererFactory.Context ctx, String texture, float scale, float wide) {
		this(ctx, texture, scale);
		this.wide = wide;
	}

	public HumanoidRenderer(EntityRendererFactory.Context ctx, String texture, float scale) {
		super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.5f * scale);
		this.tex = Arcanum.id("textures/entity/" + texture + ".png");
		this.scale = scale;
	}

	@Override
	protected void scale(T e, MatrixStack m, float amount) {
		m.scale(scale * wide, scale, scale * wide);
	}

	@Override
	public Identifier getTexture(T e) { return tex; }
}
