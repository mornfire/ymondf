package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.PhantomEchoEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class PhantomEchoRenderer extends BillboardRenderer<PhantomEchoEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/phantom_echo.png");

    public PhantomEchoRenderer(EntityRendererProvider.Context context) {
        super(context, 0.9F, 1.85F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(PhantomEchoEntity entity) {
        return TEXTURE;
    }

    @Override
    protected float alpha(PhantomEchoEntity entity) {
        return Mth.clamp(entity.fade(), 0.0F, 1.0F) * 0.75F;
    }

    @Override
    protected int tint(PhantomEchoEntity entity) {
        return entity.getVariant() == PhantomEchoEntity.VARIANT_MONSTER ? 0xACC8D2 : 0xD0C8B4;
    }
}
