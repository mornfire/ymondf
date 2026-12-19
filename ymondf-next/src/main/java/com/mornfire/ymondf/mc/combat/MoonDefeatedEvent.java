package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.mc.entity.MoonEntity;
import net.neoforged.bus.api.Event;

public class MoonDefeatedEvent extends Event {
    private final MoonEntity moon;

    public MoonDefeatedEvent(MoonEntity moon) {
        this.moon = moon;
    }

    public MoonEntity getMoon() {
        return this.moon;
    }
}
