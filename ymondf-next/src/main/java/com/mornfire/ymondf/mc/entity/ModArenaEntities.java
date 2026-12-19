package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModArenaEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ModId.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ShellEntity>> SHELL =
            ENTITIES.register(RegistryIds.ENTITY_SHELL, () -> EntityType.Builder
                    .<ShellEntity>of(ShellEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 3.6F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(RegistryIds.ENTITY_SHELL));

    public static final DeferredHolder<EntityType<?>, EntityType<MoonEntity>> MOON =
            ENTITIES.register(RegistryIds.ENTITY_MOON, () -> EntityType.Builder
                    .<MoonEntity>of(MoonEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .build(RegistryIds.ENTITY_MOON));

    public static final DeferredHolder<EntityType<?>, EntityType<MoonAvatarEntity>> AVATAR =
            ENTITIES.register(RegistryIds.ENTITY_MOON_AVATAR, () -> EntityType.Builder
                    .<MoonAvatarEntity>of(MoonAvatarEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .build(RegistryIds.ENTITY_MOON_AVATAR));

    public static final DeferredHolder<EntityType<?>, EntityType<MoonAllyEntity>> ALLY =
            ENTITIES.register(RegistryIds.ENTITY_MOON_ALLY, () -> EntityType.Builder
                    .<MoonAllyEntity>of(MoonAllyEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.2F)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build(RegistryIds.ENTITY_MOON_ALLY));

    public static final DeferredHolder<EntityType<?>, EntityType<MoonCannonEntity>> CANNON =
            ENTITIES.register(RegistryIds.ENTITY_MOON_CANNON, () -> EntityType.Builder
                    .<MoonCannonEntity>of(MoonCannonEntity::new, MobCategory.MISC)
                    .sized(1.6F, 2.2F)
                    .fireImmune()
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build(RegistryIds.ENTITY_MOON_CANNON));

    public static final DeferredHolder<EntityType<?>, EntityType<MoonHuskEntity>> HUSK =
            ENTITIES.register(RegistryIds.ENTITY_MOON_HUSK, () -> EntityType.Builder
                    .<MoonHuskEntity>of(MoonHuskEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.9F)

                    .clientTrackingRange(10)
                    .build(RegistryIds.ENTITY_MOON_HUSK));

    public static final DeferredHolder<EntityType<?>, EntityType<MoonShadeEntity>> SHADE =
            ENTITIES.register(RegistryIds.ENTITY_MOON_SHADE, () -> EntityType.Builder
                    .<MoonShadeEntity>of(MoonShadeEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.9F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(RegistryIds.ENTITY_MOON_SHADE));

    public static final DeferredHolder<EntityType<?>, EntityType<AvatarFxEntity>> AVATAR_FX =
            ENTITIES.register(RegistryIds.ENTITY_AVATAR_FX, () -> EntityType.Builder
                    .<AvatarFxEntity>of(AvatarFxEntity::new, MobCategory.MISC)
                    .sized(0.2F, 0.2F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(RegistryIds.ENTITY_AVATAR_FX));

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SHELL.get(), ShellEntity.createAttributes());
        event.put(AVATAR.get(), MoonAvatarEntity.createAttributes());
        event.put(ALLY.get(), MoonAllyEntity.createAttributes());
        event.put(HUSK.get(), MoonHuskEntity.createAttributes());
        event.put(SHADE.get(), MoonShadeEntity.createAttributes());
    }

    private ModArenaEntities() {
    }
}
