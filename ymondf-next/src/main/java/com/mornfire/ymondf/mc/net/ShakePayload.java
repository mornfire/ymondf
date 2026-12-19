package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ShakePayload(float intensity, int ticks) implements CustomPacketPayload {

    public static final Type<ShakePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "shake"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShakePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, ShakePayload::intensity,
                    ByteBufCodecs.VAR_INT, ShakePayload::ticks,
                    ShakePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ShakePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CameraShakeView.Holder.add(payload.intensity(), payload.ticks()));
    }
}
