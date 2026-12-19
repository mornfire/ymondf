package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.WindFieldEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class WindFieldRenderer extends BillboardRenderer<WindFieldEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_glow.png");

    public WindFieldRenderer(EntityRendererProvider.Context context) {
        super(context, 3.0F, 2.0F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(WindFieldEntity entity) {
        return TEXTURE;
    }

    @Override
    protected int tint(WindFieldEntity entity) {
        return 0x9FE8FF;
    }

    @Override
    protected float alpha(WindFieldEntity entity) {
        return 0.4F;
    }
}
