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
			String id = st.id();
			if (MobSpec.exists(id)) {
				reg(ModEntities.MOB_TYPES.get(id), id, st.w() * 0.6f);
			} else {
				// bandit, ghoul, cultist и любой моб без файла модели: раньше рендерера не было -> игра вылетала, когда моб появлялся рядом
				EntityRendererRegistry.register(ModEntities.MOB_TYPES.get(id), ctx -> new HumanoidRenderer<>(ctx, id, Math.max(1.0f, st.h() / 1.95f)));
			}
		}
		EntityRendererRegistry.register(ModEntities.SPELL_FX, SpellFxRenderer::new);
		reg(ModEntities.TARANTULA, "tarantula", 1.1f);
		reg(ModEntities.CRYSTAL_SPIDER, "crystal_spider", 0.7f);
		reg(ModEntities.SLIME, "gel_slime", 0.25f);
	}

	/** Боссы подземелий: та же модель, что у обычного моба, но в 1.6 раза крупнее (слизь — в 2.5 раза от обычной). */
	public static void registerBosses() {
		for (var e : ModEntities.BOSS_TYPES.entrySet()) {
			String k = e.getKey(), tex = k.equals("slime") ? "gel_slime" : k;
			float extra = k.equals("slime") ? 2.45f : (k.equals("hydra") || k.equals("tarantula")) ? 3.0f : 1.6f;
			if (MobSpec.exists(tex)) EntityRendererRegistry.register(e.getValue(), ctx -> new SpecRenderer<com.arcanum.mob.DungeonBossEntity>(ctx, tex, 1.2f, extra));
			else EntityRendererRegistry.register(e.getValue(), ctx -> new HumanoidRenderer<>(ctx, tex, extra));
		}
	}

	private static <T extends MobEntity> void reg(EntityType<? extends T> type, String id, float shadow) {
		EntityModelLayerRegistry.registerModelLayer(MobSpec.layer(id), () -> MobSpec.get(id).createModelData());
		EntityRendererRegistry.register(type, ctx -> new SpecRenderer<T>(ctx, id, shadow));
	}

	private ClientModels() {}
}
