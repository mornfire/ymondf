package com.mornfire.gmld.dialogue.net;

import com.mornfire.gmld.Gmld;
import com.mornfire.gmld.dialogue.Dialogues;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DialogueAdvancePayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DialogueAdvancePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(Gmld.MOD_ID, "dialogue_advance"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueAdvancePayload> STREAM_CODEC =
            StreamCodec.unit(new DialogueAdvancePayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DialogueAdvancePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Dialogues.advanceOne(player);
        }
    }
}
