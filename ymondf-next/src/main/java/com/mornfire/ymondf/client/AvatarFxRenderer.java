package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public class AvatarFxRenderer extends BillboardRenderer<Entity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_glow.png");

    public AvatarFxRenderer(EntityRendererProvider.Context context) {
        super(context, 1.0F, 1.0F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(Entity entity) {
        return TEXTURE;
    }

    @Override
    protected float alpha(Entity entity) {
        return 0.65F;
    }
}
