package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ConfirmPayload() implements CustomPacketPayload {

    public static final ConfirmPayload INSTANCE = new ConfirmPayload();

    public static final Type<ConfirmPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "confirm"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfirmPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConfirmPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        context.enqueueWork(() -> {
            DossierService.View view = DossierService.Holder.confirm(player, player.blockPosition());
            if (view != null) {
                PacketDistributor.sendToPlayer(player, new DossierOpenPayload(view.pages(),
                        view.collected(), view.canConfirm()));
            }
        });
    }
}
