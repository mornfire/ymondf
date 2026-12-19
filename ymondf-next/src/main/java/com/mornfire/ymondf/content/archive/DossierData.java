package com.mornfire.ymondf.content.archive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;

public record DossierData(boolean confirmed, boolean checkpoint, List<Integer> fragments) {
    public static final Codec<DossierData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("confirmed", false).forGetter(DossierData::confirmed),
            Codec.BOOL.optionalFieldOf("checkpoint", false).forGetter(DossierData::checkpoint),
            Codec.INT.listOf().optionalFieldOf("fragments", List.of()).forGetter(DossierData::fragments)
    ).apply(instance, DossierData::new));

    public DossierData {
        fragments = List.copyOf(fragments);
    }

    public boolean has(int number) {
        return fragments.contains(number);
    }

    public DossierData with(int number) {
        if (fragments.contains(number)) {
            return this;
        }
        List<Integer> next = new ArrayList<>(fragments);
        next.add(number);
        return new DossierData(confirmed, checkpoint, next);
    }

    public DossierData confirm() {
        return confirmed ? this : new DossierData(true, checkpoint, fragments);
    }

    public DossierData checkpointed() {
        return checkpoint ? this : new DossierData(confirmed, true, fragments);
    }
}
