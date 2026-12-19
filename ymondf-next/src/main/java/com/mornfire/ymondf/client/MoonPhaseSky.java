package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

public final class MoonPhaseSky extends DimensionSpecialEffects {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "moon_phase");

    public MoonPhaseSky() {
        super(Float.NaN, false, SkyType.END, true, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 base, float brightness) {
        return base.scale(0.05F);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTick) {
        return null;
    }

    @EventBusSubscriber(modid = ModId.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterDimensionSpecialEffectsEvent event) {
            event.register(ID, new MoonPhaseSky());
        }

        private Registration() {
        }
    }
}
