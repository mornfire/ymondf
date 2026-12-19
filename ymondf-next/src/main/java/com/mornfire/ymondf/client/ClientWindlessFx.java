package com.mornfire.ymondf.client;

import com.mornfire.ymondf.mc.combat.WindlessSkillFx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class ClientWindlessFx implements WindlessSkillFx {
    private final WindlessSkillFx packets = new WindlessSkillFx.PayloadFx();

    @Override
    public void lyric(ServerPlayer player, int line, int holdTicks) {
        this.packets.lyric(player, line, holdTicks);
    }

    @Override
    public void fade(ServerPlayer player, float target, int ticks, int color) {
        this.packets.fade(player, target, ticks, color);
    }

    @Override
    public void shape(ServerPlayer player, int kind, Vec3 at, Vec3 to, int color, float size,
                      int life, float param) {
        this.packets.shape(player, kind, at, to, color, size, life, param);
    }

    @Override
    public void shake(ServerPlayer player, float intensity, int ticks) {
        this.packets.shake(player, intensity, ticks);
    }
}
