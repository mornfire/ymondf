package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.NpcEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.LoggerFactory;

public class NpcRenderer extends BillboardRenderer<NpcEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/npc/npc_a.png");
    private static boolean warnedInvalidId;

    public NpcRenderer(EntityRendererProvider.Context context) {
        super(context, 0.6F, 1.8F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(NpcEntity entity) {
        String id = entity.npcId().isEmpty() ? "npc_a" : entity.npcId();
        ResourceLocation texture = ResourceLocation.tryParse(
                ModId.MOD_ID + ":textures/entity/npc/" + id + ".png");
        if (texture == null) {
            if (!warnedInvalidId) {
                warnedInvalidId = true;
                LoggerFactory.getLogger(ModId.MOD_ID).warn(
                        "[ymondf] npcId '{}' is not a valid texture path, using default skin", id);
            }
            return FALLBACK;
        }
        return texture;
    }
}
