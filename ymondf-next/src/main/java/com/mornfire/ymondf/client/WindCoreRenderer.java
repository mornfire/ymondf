package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.WindCoreEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class WindCoreRenderer extends BillboardRenderer<WindCoreEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_ring.png");

    public WindCoreRenderer(EntityRendererProvider.Context context) {
        super(context, 0.9F, 1.0F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(WindCoreEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(WindCoreEntity entity) {
        return entity.charging() ? 0xFFFFFF : 0x8FD8E8;
    }

    @Override
    protected float alpha(WindCoreEntity entity) {
        float pulse = 0.5F + 0.5F * Mth.sin(entity.tickCount * 0.18F);
        return 0.55F + 0.35F * pulse;
    }
}
