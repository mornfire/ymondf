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

public record TapeListPayload(List<String> ids, List<Component> titles, List<Integer> counts)
        implements CustomPacketPayload {

    public TapeListPayload {
        ids = PayloadGuards.truncate(ids, PayloadGuards.MAX_LIST_ENTRIES);
        titles = PayloadGuards.truncate(titles, PayloadGuards.MAX_LIST_ENTRIES);
        counts = PayloadGuards.truncate(counts, PayloadGuards.MAX_LIST_ENTRIES);
    }

    public static final Type<TapeListPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "tape_list"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TapeListPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), TapeListPayload::ids,
                    ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()),
                    TapeListPayload::titles,
                    ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), TapeListPayload::counts,
                    TapeListPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TapeListPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TapeViewer.Holder.openList(payload.ids(), payload.titles(),
                payload.counts()));
    }
}
