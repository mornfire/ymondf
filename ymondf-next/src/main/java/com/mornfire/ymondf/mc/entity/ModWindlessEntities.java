package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModWindlessEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ModId.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<WindlessEntity>> WINDLESS =
            ENTITIES.register(RegistryIds.ENTITY_WINDLESS, () -> EntityType.Builder
                    .<WindlessEntity>of(WindlessEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 1.6F)
                    .fireImmune()
                    .noSummon()
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build(RegistryIds.ENTITY_WINDLESS));

    public static final DeferredHolder<EntityType<?>, EntityType<WindTornadoEntity>> TORNADO =
            ENTITIES.register(RegistryIds.ENTITY_WIND_TORNADO, () -> EntityType.Builder
                    .<WindTornadoEntity>of(WindTornadoEntity::new, MobCategory.MISC)
                    .sized(1.0F, 2.0F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build(RegistryIds.ENTITY_WIND_TORNADO));

    public static final DeferredHolder<EntityType<?>, EntityType<WindGustEntity>> GUST =
            ENTITIES.register(RegistryIds.ENTITY_WIND_GUST, () -> EntityType.Builder
                    .<WindGustEntity>of(WindGustEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.8F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build(RegistryIds.ENTITY_WIND_GUST));

    public static final DeferredHolder<EntityType<?>, EntityType<WindBulletEntity>> BULLET =
            ENTITIES.register(RegistryIds.ENTITY_WIND_BULLET, () -> EntityType.Builder
                    .<WindBulletEntity>of(WindBulletEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.6F)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(RegistryIds.ENTITY_WIND_BULLET));

    public static final DeferredHolder<EntityType<?>, EntityType<WindFieldEntity>> FIELD =
            ENTITIES.register(RegistryIds.ENTITY_WIND_FIELD, () -> EntityType.Builder
                    .<WindFieldEntity>of(WindFieldEntity::new, MobCategory.MISC)
                    .sized(3.0F, 2.0F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .updateInterval(4)
                    .build(RegistryIds.ENTITY_WIND_FIELD));

    public static final DeferredHolder<EntityType<?>, EntityType<WindCoreEntity>> CORE =
            ENTITIES.register(RegistryIds.ENTITY_WIND_CORE, () -> EntityType.Builder
                    .<WindCoreEntity>of(WindCoreEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 1.0F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build(RegistryIds.ENTITY_WIND_CORE));

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(WINDLESS.get(), WindlessEntity.attributes().build());
        event.put(GUST.get(), WindGustEntity.attributes().build());
        event.put(CORE.get(), WindCoreEntity.attributes().build());
    }

    private ModWindlessEntities() {
    }
}
