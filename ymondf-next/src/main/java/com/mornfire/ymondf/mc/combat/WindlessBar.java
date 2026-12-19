package com.mornfire.ymondf.mc.combat;

import java.util.Collection;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;

public final class WindlessBar {
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("ymondf.windless.bar"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);

    public WindlessBar() {
        this.bar.setDarkenScreen(true);
        this.bar.setCreateWorldFog(false);
    }

    public static float progress(boolean phaseTwo, float health, float maxHealth,
                                 double phaseTwoStart, double phaseTwoCeil) {
        if (maxHealth <= 0.0F) {
            return 0.0F;
        }
        float within = Mth.clamp(health / maxHealth, 0.0F, 1.0F);
        if (!phaseTwo) {
            return 0.5F + within * 0.5F;
        }

        double start = phaseTwoStart > 0.0D ? phaseTwoStart : within;
        if (start <= 0.0D) {
            return 0.0F;
        }
        return (float) Mth.clamp(phaseTwoCeil * (within / start), 0.0D, 1.0D);
    }

    public void update(float progress) {
        this.bar.setProgress(Mth.clamp(progress, 0.0F, 1.0F));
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
