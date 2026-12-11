package com.arcanum.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Универсальная модель моба, собранная из JSON (MobSpec): ходьба, взмах, покачивание, поворот головы. */
public class SpecModel<T extends LivingEntity> extends EntityModel<T> {
	private final ModelPart root;
	private final List<ModelPart> parts = new ArrayList<>();
	private final List<MobSpec.PartSpec> specs;
	private final float invScale;

	private static Function<Identifier, RenderLayer> layerFn(MobSpec s) {
		return s.translucent ? RenderLayer::getEntityTranslucent : RenderLayer::getEntityCutoutNoCull;
	}

	public SpecModel(ModelPart root, MobSpec spec) {
		super(layerFn(spec));
		this.root = root;
		this.specs = spec.parts;
		this.invScale = 1.0f / spec.scale;
		Map<String, ModelPart> byName = new HashMap<>();
		for (MobSpec.PartSpec p : spec.parts) {
			ModelPart parent = p.parent == null ? root : byName.get(p.parent);
			ModelPart mp = parent.getChild(p.name);
			byName.put(p.name, mp);
			parts.add(mp);
		}
	}

	private static void add(ModelPart p, int ax, float v) {
		if (ax == 0) p.pitch += v;
		else if (ax == 1) p.yaw += v;
		else p.roll += v;
	}

	@Override
	public void setAngles(T entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
		for (int i = 0; i < parts.size(); i++) {
			ModelPart p = parts.get(i);
			p.resetTransform();
			for (MobSpec.Anim a : specs.get(i).anims) {
				switch (a.t) {
					case "head" -> {
						p.pitch += headPitch * 0.017453292f * a.f;
						p.yaw += headYaw * 0.017453292f * a.f;
					}
					case "swing" -> add(p, a.ax, MathHelper.cos(limbAngle * a.sp + a.ph) * a.amp * limbDistance);
					case "lift" -> add(p, a.ax, Math.abs(MathHelper.sin(limbAngle * a.sp + a.ph)) * a.amp * limbDistance);
					case "sway" -> add(p, a.ax, MathHelper.sin(animationProgress * a.sp + a.ph) * a.amp);
					case "attack" -> add(p, a.ax, -MathHelper.sin(entity.handSwingProgress * (float) Math.PI) * a.amp);
					case "bob" -> p.pivotY += MathHelper.sin(animationProgress * a.sp + a.ph) * a.amp * invScale;
					default -> {}
				}
			}
		}
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
		root.render(matrices, vertices, light, overlay, color);
	}
}
