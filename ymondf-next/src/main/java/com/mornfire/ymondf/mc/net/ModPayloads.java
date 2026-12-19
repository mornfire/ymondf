package com.mornfire.ymondf.mc.net;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModPayloads {
    private static final String PROTOCOL = "1";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);

        registrar.playToClient(FragmentOpenPayload.TYPE, FragmentOpenPayload.STREAM_CODEC,
                FragmentOpenPayload::handle);
        registrar.playToServer(FragmentRequestPayload.TYPE, FragmentRequestPayload.STREAM_CODEC,
                FragmentRequestPayload::handle);

        registrar.playToClient(DossierOpenPayload.TYPE, DossierOpenPayload.STREAM_CODEC,
                DossierOpenPayload::handle);
        registrar.playToServer(PageSeenPayload.TYPE, PageSeenPayload.STREAM_CODEC,
                PageSeenPayload::handle);
        registrar.playToServer(ConfirmPayload.TYPE, ConfirmPayload.STREAM_CODEC,
                ConfirmPayload::handle);
        registrar.playToClient(QuestSyncPayload.TYPE, QuestSyncPayload.STREAM_CODEC,
                QuestSyncPayload::handle);
        registrar.playToClient(ScatterTextPayload.TYPE, ScatterTextPayload.STREAM_CODEC,
                ScatterTextPayload::handle);
        registrar.playToClient(FadePayload.TYPE, FadePayload.STREAM_CODEC, FadePayload::handle);
        registrar.playToClient(ShakePayload.TYPE, ShakePayload.STREAM_CODEC, ShakePayload::handle);
        registrar.playToClient(SkillFxPayload.TYPE, SkillFxPayload.STREAM_CODEC,
                SkillFxPayload::handle);
        registrar.playToClient(WindlessLyricPayload.TYPE, WindlessLyricPayload.STREAM_CODEC,
                WindlessLyricPayload::handle);
        registrar.playToClient(TapeListPayload.TYPE, TapeListPayload.STREAM_CODEC,
                TapeListPayload::handle);
        registrar.playToClient(TapeVolumePayload.TYPE, TapeVolumePayload.STREAM_CODEC,
                TapeVolumePayload::handle);
        registrar.playToServer(TapeRequestPayload.TYPE, TapeRequestPayload.STREAM_CODEC,
                TapeRequestPayload::handle);
    }

    private ModPayloads() {
    }
}
