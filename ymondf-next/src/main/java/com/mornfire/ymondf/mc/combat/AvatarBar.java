package com.mornfire.ymondf.mc.combat;

import java.util.Collection;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;

public final class AvatarBar {
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("ymondf.avatar.bar"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);

    public AvatarBar() {
        this.bar.setDarkenScreen(true);
    }

    public static float progress(int phase, float health, float maxHealth, int phaseCount) {
        if (maxHealth <= 0.0F || phaseCount <= 0) {
            return 0.0F;
        }
        float within = Mth.clamp(health / maxHealth, 0.0F, 1.0F);
        return Mth.clamp(1.0F - (phase + (1.0F - within)) / phaseCount, 0.0F, 1.0F);
    }

    public static BossEvent.BossBarColor color(int phase) {
        return switch (phase) {
            case 0 -> BossEvent.BossBarColor.BLUE;
            case 1 -> BossEvent.BossBarColor.PURPLE;
            case 2 -> BossEvent.BossBarColor.WHITE;
            default -> BossEvent.BossBarColor.RED;
        };
    }

    public void update(float value, BossEvent.BossBarColor color) {
        this.bar.setProgress(Mth.clamp(value, 0.0F, 1.0F));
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
