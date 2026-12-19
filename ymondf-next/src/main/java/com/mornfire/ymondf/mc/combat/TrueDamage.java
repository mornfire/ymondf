package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class TrueDamage {
    public static final ResourceKey<DamageType> TYPE =
            ResourceKey.create(Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "true_damage"));

    public static boolean hit(ServerLevel level, LivingEntity target, Entity source,
                              float amount) {
        if (level == null || target == null || !target.isAlive() || amount <= 0.0F) {
            return false;
        }
        DamageSource damage = source == null
                ? level.damageSources().source(TYPE)
                : level.damageSources().source(TYPE, source);
        return target.hurt(damage, amount);
    }

    private TrueDamage() {
    }
}
