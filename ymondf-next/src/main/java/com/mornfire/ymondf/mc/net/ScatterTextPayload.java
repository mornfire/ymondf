package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ScatterTextPayload(boolean active, String text) implements CustomPacketPayload {

    public ScatterTextPayload {
        text = PayloadGuards.truncate(text, PayloadGuards.MAX_SCATTER_TEXT);
    }

    public static final Type<ScatterTextPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "scatter_text"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ScatterTextPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, ScatterTextPayload::active,
                    ByteBufCodecs.STRING_UTF8, ScatterTextPayload::text,
                    ScatterTextPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ScatterTextPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ScatterTextView.Holder.apply(payload.active(), payload.text()));
    }
}
