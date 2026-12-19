package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PageSeenPayload(int pageIndex) implements CustomPacketPayload {

    public PageSeenPayload {
        pageIndex = PayloadGuards.clamp(pageIndex, 0, PayloadGuards.MAX_PAGE_INDEX);
    }

    public static final Type<PageSeenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "page_seen"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PageSeenPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, PageSeenPayload::pageIndex,
                    PageSeenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PageSeenPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> DossierService.Holder.markPageSeen(player, payload.pageIndex()));
    }
}
