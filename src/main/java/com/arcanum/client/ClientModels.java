package com.arcanum.client;

import com.arcanum.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;

/** Подключает модели мобов, нарисованные по присланным фото. */
public final class ClientModels {
	public static void register() {
		// Регистрируем рендерер для каждого моба из ModEntities.MOBS.
		// Ранее bandit, ghoul и cultist пропускались, из-за чего
		// при их появлении клиент падал с NullPointerException.
		for (ModEntities.Stats st : ModEntities.MOBS) {
			reg(ModEntities.MOB_TYPES.get(st.id()), st.id(), st.w() * 0.6f);
		}
		reg(ModEntities.TARANTULA, "tarantula", 1.1f);
		reg(ModEntities.CRYSTAL_SPIDER, "crystal_spider", 0.7f);
		reg(ModEntities.SLIME, "gel_slime", 0.25f);
	}

	private static <T extends MobEntity> void reg(EntityType<? extends T> type, String id, float shadow) {
		EntityModelLayerRegistry.registerModelLayer(MobSpec.layer(id), () -> MobSpec.get(id).createModelData());
		EntityRendererRegistry.register(type, ctx -> new SpecRenderer<T>(ctx, id, shadow));
	}

	private ClientModels() {}
}
