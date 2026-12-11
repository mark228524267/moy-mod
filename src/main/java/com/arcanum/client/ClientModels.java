package com.arcanum.client;

import com.arcanum.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;

/** Подключает модели мобов, нарисованные по присланным фото. */
public final class ClientModels {
	public static void register() {
		for (ModEntities.Stats st : ModEntities.MOBS) {
			switch (st.id()) {
				case "goblin", "orc", "cyclops", "minotaur", "hellhound", "skeleton_knight", "dark_knight", "golem_guardian", "hydra" ->
						reg(ModEntities.MOB_TYPES.get(st.id()), st.id(), st.w() * 0.6f);
				default -> {
					// bandit, ghoul, cultist: раньше рендерера не было -> NPE и вылет игры. Используем гуманоидный рендерер с их текстурами.
					EntityRendererRegistry.register(ModEntities.MOB_TYPES.get(st.id()),
							ctx -> new HumanoidRenderer<>(ctx, st.id(), 1.0f));
				}
			}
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
