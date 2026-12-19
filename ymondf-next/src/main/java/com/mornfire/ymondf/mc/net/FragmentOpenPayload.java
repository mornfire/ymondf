package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FragmentOpenPayload(int number, int texture, Component title, Component body,
                                  boolean fromDossier, String tapeVoice, float tapeSeconds,
                                  String tapeLabel) implements CustomPacketPayload {
    public static final Type<FragmentOpenPayload> TYPE =
            new Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                    "fragment_open"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FragmentOpenPayload> STREAM_CODEC =
            StreamCodec.of(FragmentOpenPayload::encode, FragmentOpenPayload::decode);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encode(RegistryFriendlyByteBuf buffer, FragmentOpenPayload payload) {
        buffer.writeVarInt(payload.number());
        buffer.writeVarInt(payload.texture());
        ComponentSerialization.STREAM_CODEC.encode(buffer, payload.title());
        ComponentSerialization.STREAM_CODEC.encode(buffer, payload.body());
        buffer.writeBoolean(payload.fromDossier());
        buffer.writeUtf(payload.tapeVoice(), 256);
        buffer.writeFloat(payload.tapeSeconds());
        buffer.writeUtf(payload.tapeLabel(), 32);
    }

    private static FragmentOpenPayload decode(RegistryFriendlyByteBuf buffer) {
        int number = buffer.readVarInt();
        int texture = buffer.readVarInt();
        Component title = ComponentSerialization.STREAM_CODEC.decode(buffer);
        Component body = ComponentSerialization.STREAM_CODEC.decode(buffer);
        boolean fromDossier = buffer.readBoolean();
        String tapeVoice = buffer.readUtf(256);
        float tapeSeconds = buffer.readFloat();
        String tapeLabel = buffer.readUtf(32);
        return new FragmentOpenPayload(number, texture, title, body, fromDossier, tapeVoice,
                tapeSeconds, tapeLabel);
    }

    public static void handle(FragmentOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FragmentViewer.Holder.open(payload.number(), payload.texture(),
                payload.title(), payload.body(), payload.fromDossier(), payload.tapeVoice(),
                payload.tapeSeconds(), payload.tapeLabel()));
    }
}
