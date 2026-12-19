package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DossierOpenPayload(List<Component> pages, List<Integer> collected, boolean canConfirm)
        implements CustomPacketPayload {

    public DossierOpenPayload {
        pages = PayloadGuards.truncate(pages, PayloadGuards.MAX_LIST_ENTRIES);
        collected = PayloadGuards.truncate(collected, PayloadGuards.MAX_LIST_ENTRIES);
    }

    public static final Type<DossierOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "dossier_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DossierOpenPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()),
                    DossierOpenPayload::pages,
                    ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), DossierOpenPayload::collected,
                    ByteBufCodecs.BOOL, DossierOpenPayload::canConfirm,
                    DossierOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DossierOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> DossierViewer.Holder.open(payload.pages(), payload.collected(),
                payload.canConfirm()));
    }
}
