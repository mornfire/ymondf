package com.mornfire.ymondf.mc.effect;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, ModId.MOD_ID);

    public static final DeferredHolder<MobEffect, MobEffect> MOON_ECLIPSE =
            EFFECTS.register(RegistryIds.EFFECT_MOON_ECLIPSE, MoonEclipse::new);
    public static final DeferredHolder<MobEffect, MobEffect> VOID_COLLAPSE =
            EFFECTS.register(RegistryIds.EFFECT_VOID_COLLAPSE, VoidCollapse::new);

    public static final class MoonEclipse extends MobEffect {
        private MoonEclipse() {
            super(MobEffectCategory.HARMFUL, 0x6A5CFF);
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            entity.hurt(entity.damageSources().magic(), 1.0F);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 20 == 0;
        }
    }

    public static final class VoidCollapse extends MobEffect {
        private VoidCollapse() {
            super(MobEffectCategory.HARMFUL, 0x3A1F5A);
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return false;
        }
    }

    private ModEffects() {
    }
}
