package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class WindlessRenderer extends BillboardRenderer<WindlessEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_glow.png");

    public WindlessRenderer(EntityRendererProvider.Context context) {
        super(context, 2.4F, 2.4F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(WindlessEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(WindlessEntity entity) {
        return entity.syncedPhaseTwo() ? 0x7FD8FF : 0xE8F4FF;
    }

    @Override
    protected float alpha(WindlessEntity entity) {
        return 0.85F;
    }
}
