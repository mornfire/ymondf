package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.WindBulletEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class WindBulletRenderer extends BillboardRenderer<WindBulletEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_glow.png");

    public WindBulletRenderer(EntityRendererProvider.Context context) {
        super(context, 0.4F, 0.4F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(WindBulletEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(WindBulletEntity entity) {
        return entity.elementColor();
    }
}
