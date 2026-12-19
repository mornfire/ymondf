package com.mornfire.ymondf.mc.net;

import com.mornfire.ymondf.content.tape.TapeCatalog;
import com.mornfire.ymondf.core.ModId;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TapeVolumePayload(int volume, int offset, int total, List<String> ids,
                                List<String> voices, List<Component> speakers,
                                List<Component> texts, List<Float> seconds)
        implements CustomPacketPayload {

    public static final int WINDOW = 96;

    public TapeVolumePayload {
        ids = PayloadGuards.truncate(ids, WINDOW);
        voices = PayloadGuards.truncate(voices, WINDOW);
        speakers = PayloadGuards.truncate(speakers, WINDOW);
        texts = PayloadGuards.truncate(texts, WINDOW);
        seconds = PayloadGuards.truncate(seconds, WINDOW);
    }

    public static final Type<TapeVolumePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "tape_volume"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TapeVolumePayload> STREAM_CODEC =
            StreamCodec.of(TapeVolumePayload::encode, TapeVolumePayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, TapeVolumePayload payload) {
        buf.writeVarInt(payload.volume);
        buf.writeVarInt(payload.offset);
        buf.writeVarInt(payload.total);
        writeStrings(buf, payload.ids);
        writeStrings(buf, payload.voices);
        buf.writeVarInt(payload.speakers.size());
        for (Component speaker : payload.speakers) {
            ComponentSerialization.STREAM_CODEC.encode(buf, speaker);
        }
        buf.writeVarInt(payload.texts.size());
        for (Component text : payload.texts) {
            ComponentSerialization.STREAM_CODEC.encode(buf, text);
        }
        buf.writeVarInt(payload.seconds.size());
        for (Float second : payload.seconds) {
            buf.writeFloat(second);
        }
    }

    private static TapeVolumePayload decode(RegistryFriendlyByteBuf buf) {
        int volume = buf.readVarInt();
        int offset = buf.readVarInt();
        int total = buf.readVarInt();
        List<String> ids = readStrings(buf);
        List<String> voices = readStrings(buf);
        int speakersSize = buf.readVarInt();
        List<Component> speakers = new ArrayList<>(speakersSize);
        for (int index = 0; index < speakersSize; index++) {
            speakers.add(ComponentSerialization.STREAM_CODEC.decode(buf));
        }
        int textsSize = buf.readVarInt();
        List<Component> texts = new ArrayList<>(textsSize);
        for (int index = 0; index < textsSize; index++) {
            texts.add(ComponentSerialization.STREAM_CODEC.decode(buf));
        }
        int secondsSize = buf.readVarInt();
        List<Float> seconds = new ArrayList<>(secondsSize);
        for (int index = 0; index < secondsSize; index++) {
            seconds.add(buf.readFloat());
        }
        return new TapeVolumePayload(volume, offset, total, ids, voices, speakers, texts, seconds);
    }

    private static void writeStrings(RegistryFriendlyByteBuf buf, List<String> values) {
        buf.writeVarInt(values.size());
        for (String value : values) {
            buf.writeUtf(value == null ? "" : value);
        }
    }

    private static List<String> readStrings(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<String> values = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            values.add(buf.readUtf());
        }
        return values;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TapeVolumePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TapeViewer.Holder.showVolume(payload));
    }

    public static TapeVolumePayload slice(TapeCatalog catalog, int volume, int offset,
                                          String lang) {
        List<TapeCatalog.TapeVolume> volumes = catalog.volumes();
        int index = Math.max(0, Math.min(volume, volumes.size() - 1));
        TapeCatalog.TapeVolume found = volumes.isEmpty() ? null : volumes.get(index);
        int total = found == null ? 0 : found.lines().size();
        int start = Math.max(0, Math.min(offset, Math.max(0, total - 1)));
        int end = Math.min(total, start + WINDOW);
        List<String> ids = new ArrayList<>();
        List<String> voices = new ArrayList<>();
        List<Component> speakers = new ArrayList<>();
        List<Component> texts = new ArrayList<>();
        List<Float> seconds = new ArrayList<>();
        if (found != null) {
            for (int lineIndex = start; lineIndex < end; lineIndex++) {
                TapeCatalog.TapeLine line = found.lines().get(lineIndex);
                ids.add(line.id());
                voices.add(line.voiceFor(lang));
                speakers.add(Component.translatable("ymondf.tape.speaker." + line.speaker()));
                texts.add(Component.translatable(line.text()));
                seconds.add(line.secondsFor(lang));
            }
        }
        return new TapeVolumePayload(index, start, total, ids, voices, speakers, texts, seconds);
    }
}
