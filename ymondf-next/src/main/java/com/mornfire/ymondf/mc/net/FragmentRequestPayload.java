package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.content.tape.TapeCatalog;
import com.mornfire.ymondf.content.tape.TapeLanguages;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FragmentRequestPayload(int number) implements CustomPacketPayload {
    public static final Type<FragmentRequestPayload> TYPE =
            new Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                    "fragment_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FragmentRequestPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FragmentRequestPayload::number,
                    FragmentRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FragmentRequestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        FragmentLibrary library = YmondfMod.services().get(FragmentLibrary.class);
        library.byNumber(payload.number()).ifPresent(article ->
                PacketDistributor.sendToPlayer(player,
                        open(article, true, TapeLanguages.normalize(player.getLanguage()))));
    }

    /** 组装残页打开载荷；若该残页挂在某条审听带上，同时带上语音与带号。 */
    public static FragmentOpenPayload open(FragmentArticle article, boolean fromDossier,
                                           String lang) {
        TapeCatalog tapes = YmondfMod.services().find(TapeCatalog.class).orElse(null);
        TapeCatalog.TapeLine tape = tapes == null ? null
                : tapes.findFragmentLine(article.number());
        String voice = tape == null ? "" : tape.voiceFor(lang);
        float seconds = tape == null ? 0.0F : tape.secondsFor(lang);
        String label = tape == null ? "" : tapeLabel(tape);
        return new FragmentOpenPayload(article.number(), article.texture(),
                Component.translatable(article.titleKey()),
                Component.translatable(article.bodyKey()), fromDossier, voice, seconds, label);
    }

    private static String tapeLabel(TapeCatalog.TapeLine tape) {
        String volume = tape.volume().startsWith("vol_") ? tape.volume().substring(4)
                : tape.volume();
        String line = tape.id();
        int cut = line.lastIndexOf('_');
        String number = cut >= 0 ? line.substring(cut + 1) : line;
        return volume + "-" + number;
    }
}
