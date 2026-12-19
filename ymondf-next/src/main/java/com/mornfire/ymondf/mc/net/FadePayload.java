package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FadePayload(float target, int ticks, int color) implements CustomPacketPayload {

    public static final Type<FadePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "screen_fade"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FadePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, FadePayload::target,
                    ByteBufCodecs.VAR_INT, FadePayload::ticks,
                    ByteBufCodecs.INT, FadePayload::color,
                    FadePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FadePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ScreenFadeView.Holder.apply(payload.target(), payload.ticks(),
                payload.color()));
    }
}
