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
 * 三座核对点精英的实体登记（守门者 / 报信者 / 命名者）。
 */
public final class ModEliteEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ModId.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<EliteEntity>> GATEKEEPER =
            ENTITIES.register(RegistryIds.ENTITY_ELITE_GATEKEEPER, () -> EntityType.Builder
                    .<EliteEntity>of((type, level) -> new EliteEntity(type, level,
                            EliteEntity.Variant.GATEKEEPER), MobCategory.MONSTER)
                    .sized(0.8F, 2.2F)
                    .clientTrackingRange(16)
                    .build(RegistryIds.ENTITY_ELITE_GATEKEEPER));

    public static final DeferredHolder<EntityType<?>, EntityType<EliteEntity>> HERALD =
            ENTITIES.register(RegistryIds.ENTITY_ELITE_HERALD, () -> EntityType.Builder
                    .<EliteEntity>of((type, level) -> new EliteEntity(type, level,
                            EliteEntity.Variant.HERALD), MobCategory.MONSTER)
                    .sized(0.8F, 2.2F)
                    .clientTrackingRange(16)
                    .build(RegistryIds.ENTITY_ELITE_HERALD));

    public static final DeferredHolder<EntityType<?>, EntityType<EliteEntity>> NAMER =
            ENTITIES.register(RegistryIds.ENTITY_ELITE_NAMER, () -> EntityType.Builder
                    .<EliteEntity>of((type, level) -> new EliteEntity(type, level,
                            EliteEntity.Variant.NAMER), MobCategory.MONSTER)
                    .sized(0.8F, 2.2F)
                    .clientTrackingRange(16)
                    .build(RegistryIds.ENTITY_ELITE_NAMER));

    public static final DeferredHolder<EntityType<?>, EntityType<EliteEntity>> NAMER_SECOND =
            ENTITIES.register(RegistryIds.ENTITY_ELITE_NAMER_SECOND, () -> EntityType.Builder
                    .<EliteEntity>of((type, level) -> new EliteEntity(type, level,
                            EliteEntity.Variant.NAMER_SECOND), MobCategory.MONSTER)
                    .sized(0.9F, 3.1F)
                    .clientTrackingRange(16)
                    .build(RegistryIds.ENTITY_ELITE_NAMER_SECOND));

    private ModEliteEntities() {
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(GATEKEEPER.get(),
                EliteEntity.createAttributes(EliteEntity.Variant.GATEKEEPER));
        event.put(HERALD.get(), EliteEntity.createAttributes(EliteEntity.Variant.HERALD));
        event.put(NAMER.get(), EliteEntity.createAttributes(EliteEntity.Variant.NAMER));
        event.put(NAMER_SECOND.get(),
                EliteEntity.createAttributes(EliteEntity.Variant.NAMER_SECOND));
    }
}
