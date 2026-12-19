package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 三助祭的实体登记（启 / 录 / 封）。
 */
public final class ModAcolyteEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ModId.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<AcolyteEntity>> QI =
            register(RegistryIds.ENTITY_ACOLYTE_QI, AcolyteEntity.Variant.QI);

    public static final DeferredHolder<EntityType<?>, EntityType<AcolyteEntity>> LU =
            register(RegistryIds.ENTITY_ACOLYTE_LU, AcolyteEntity.Variant.LU);

    public static final DeferredHolder<EntityType<?>, EntityType<AcolyteEntity>> FENG =
            register(RegistryIds.ENTITY_ACOLYTE_FENG, AcolyteEntity.Variant.FENG);

    private ModAcolyteEntities() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<AcolyteEntity>> register(
            String id, AcolyteEntity.Variant variant) {
        return ENTITIES.register(id, () -> EntityType.Builder
                .<AcolyteEntity>of((type, level) -> new AcolyteEntity(type, level, variant),
                        MobCategory.MISC)
                .sized(0.6F, 2.4F)
                .clientTrackingRange(16)
                .build(id));
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(QI.get(), AcolyteEntity.createAttributes());
        event.put(LU.get(), AcolyteEntity.createAttributes());
        event.put(FENG.get(), AcolyteEntity.createAttributes());
    }
}
