package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.WindGustEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class WindGustRenderer extends BillboardRenderer<WindGustEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_beam.png");

    public WindGustRenderer(EntityRendererProvider.Context context) {
        super(context, 0.8F, 1.8F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(WindGustEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(WindGustEntity entity) {
        return entity.elementColor();
    }

    @Override
    protected float alpha(WindGustEntity entity) {
        return 0.75F;
    }
}
