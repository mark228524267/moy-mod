package com.arcanum.client;

import com.arcanum.Arcanum;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.util.Identifier;

/** Рендерер мобов Arcanum с собственными моделями по фото (MobSpec + текстура textures/entity/ID.png). */
public class SpecRenderer<T extends MobEntity> extends MobEntityRenderer<T, SpecModel<T>> {
	private final Identifier tex;
	private final float scale;

	public SpecRenderer(EntityRendererFactory.Context ctx, String id, float shadow) {
		super(ctx, new SpecModel<T>(ctx.getPart(MobSpec.layer(id)), MobSpec.get(id)), shadow);
		this.tex = Arcanum.id("textures/entity/" + id + ".png");
		this.scale = MobSpec.get(id).scale;
	}

	@Override
	protected void scale(T entity, MatrixStack matrices, float amount) {
		float s = scale;
		if (entity instanceof SlimeEntity slime) s *= slime.getSize();
		matrices.scale(s, s, s);
	}

	@Override
	public Identifier getTexture(T entity) { return tex; }
}
