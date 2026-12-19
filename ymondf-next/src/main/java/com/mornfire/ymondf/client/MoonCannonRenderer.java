package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonCannonEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class MoonCannonRenderer extends BillboardRenderer<MoonCannonEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/moon_cannon.png");

    public MoonCannonRenderer(EntityRendererProvider.Context context) {
        super(context, 1.8F, 2.2F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(MoonCannonEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(MoonCannonEntity entity) {
        return entity.isCharged() ? 0xBFEFFF : 0xFFFFFF;
    }
}
