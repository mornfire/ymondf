package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.content.tape.TapeCatalog;
import com.mornfire.ymondf.content.tape.TapeLanguages;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TapeRequestPayload(int volume, int offset) implements CustomPacketPayload {

    public static final Type<TapeRequestPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "tape_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TapeRequestPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, TapeRequestPayload::volume,
                    ByteBufCodecs.VAR_INT, TapeRequestPayload::offset,
                    TapeRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TapeRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            TapeCatalog catalog = YmondfMod.services().find(TapeCatalog.class).orElse(null);
            if (catalog == null || catalog.volumes().isEmpty()) {
                return;
            }
            int volume = Math.max(0, Math.min(payload.volume(), catalog.volumes().size() - 1));
            PacketDistributor.sendToPlayer(player,
                    TapeVolumePayload.slice(catalog, volume, payload.offset(),
                            TapeLanguages.normalize(player.getLanguage())));
        });
    }
}
