package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record WindlessLyricPayload(int line, int holdTicks) implements CustomPacketPayload {

    public static final int MIN_LINE = 0;
    public static final int MAX_LINE = 32;
    public static final int MIN_HOLD_TICKS = 20;
    public static final int MAX_HOLD_TICKS = 20 * 10;

    public WindlessLyricPayload {
        line = PayloadGuards.clamp(line, MIN_LINE, MAX_LINE);
        holdTicks = PayloadGuards.clamp(holdTicks, MIN_HOLD_TICKS, MAX_HOLD_TICKS);
    }

    public static final Type<WindlessLyricPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "windless_lyric"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WindlessLyricPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, WindlessLyricPayload::line,
                    ByteBufCodecs.VAR_INT, WindlessLyricPayload::holdTicks,
                    WindlessLyricPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WindlessLyricPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> WindlessLyricView.Holder.show(payload.line(), payload.holdTicks()));
    }
}
