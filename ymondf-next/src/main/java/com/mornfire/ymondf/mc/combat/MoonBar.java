package com.mornfire.ymondf.mc.combat;

import java.util.Collection;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;

public final class MoonBar {
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("ymondf.moon.bar"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);

    public MoonBar() {
        this.bar.setDarkenScreen(true);
    }

    public static float progress(float moonProgress) {
        return Mth.clamp(moonProgress, 0.0F, 1.0F);
    }

    public static BossEvent.BossBarColor color(MoonPhases phase) {
        return switch (phase) {
            case NEW_MOON -> BossEvent.BossBarColor.BLUE;
            case FIRST_QUARTER -> BossEvent.BossBarColor.PURPLE;
            case FULL_MOON -> BossEvent.BossBarColor.WHITE;
            case LAST_QUARTER -> BossEvent.BossBarColor.RED;
        };
    }

    public void update(float value, BossEvent.BossBarColor color) {
        this.bar.setProgress(progress(value));
        this.bar.setColor(color);
    }

    public void sync(Collection<ServerPlayer> nearby) {
        for (ServerPlayer player : nearby) {
            if (!this.bar.getPlayers().contains(player)) {
                this.bar.addPlayer(player);
            }
        }
        for (ServerPlayer player : List.copyOf(this.bar.getPlayers())) {
            if (!nearby.contains(player)) {
                this.bar.removePlayer(player);
            }
        }
    }

    public ServerBossEvent event() {
        return this.bar;
    }

    public void dispose() {
        this.bar.removeAllPlayers();
    }
}
