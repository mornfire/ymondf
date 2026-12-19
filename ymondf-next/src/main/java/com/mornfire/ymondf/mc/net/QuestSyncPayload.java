package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.core.ModId;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record QuestSyncPayload(int stage, int total, String objective, boolean mwChapter,
                               List<String> done, List<String> steps)
        implements CustomPacketPayload {

    public QuestSyncPayload {
        done = PayloadGuards.truncate(done, PayloadGuards.MAX_LIST_ENTRIES);
        steps = PayloadGuards.truncate(steps, PayloadGuards.MAX_LIST_ENTRIES);
    }

    public static final Type<QuestSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "quest_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, QuestSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, QuestSyncPayload::stage,
                    ByteBufCodecs.VAR_INT, QuestSyncPayload::total,
                    ByteBufCodecs.STRING_UTF8, QuestSyncPayload::objective,
                    ByteBufCodecs.BOOL, QuestSyncPayload::mwChapter,
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), QuestSyncPayload::done,
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), QuestSyncPayload::steps,
                    QuestSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(QuestSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> QuestSyncView.Holder.update(payload.stage(), payload.total(),
                payload.objective(), payload.mwChapter(), payload.done(), payload.steps()));
    }
}
