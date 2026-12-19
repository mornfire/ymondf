package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.MoonPhases;
import com.mornfire.ymondf.mc.entity.MoonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class MoonRenderer extends BillboardRenderer<MoonEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/moon_halo.png");

    public MoonRenderer(EntityRendererProvider.Context context) {
        super(context, 5.0F, 5.0F, 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(MoonEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(MoonEntity entity) {
        return switch (entity.phase()) {
            case NEW_MOON -> 0x8FA0D8;
            case FIRST_QUARTER -> 0xA98FD8;
            case FULL_MOON -> 0xF0EAF2;
            case LAST_QUARTER -> 0xD89A9A;
        };
    }

    @Override
    protected float alpha(MoonEntity entity) {
        return entity.isDefeated() ? 0.35F : 0.95F;
    }
}
