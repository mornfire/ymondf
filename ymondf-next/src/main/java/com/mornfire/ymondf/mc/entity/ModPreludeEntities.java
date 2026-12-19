package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModPreludeEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ModId.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<PhantomEchoEntity>> PHANTOM_ECHO =
            ENTITIES.register(RegistryIds.ENTITY_PHANTOM_ECHO, () -> EntityType.Builder
                    .<PhantomEchoEntity>of(PhantomEchoEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(RegistryIds.ENTITY_PHANTOM_ECHO));

    public static final DeferredHolder<EntityType<?>, EntityType<NpcEntity>> NPC =
            ENTITIES.register(RegistryIds.ENTITY_NPC, () -> EntityType.Builder
                    .<NpcEntity>of(NpcEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(RegistryIds.ENTITY_NPC));

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(NPC.get(), Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .build());
    }

    private ModPreludeEntities() {
    }
}
