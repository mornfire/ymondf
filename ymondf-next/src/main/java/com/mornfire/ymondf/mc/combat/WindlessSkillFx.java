package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.mc.net.FadePayload;
import com.mornfire.ymondf.mc.net.ShakePayload;
import com.mornfire.ymondf.mc.net.SkillFxPayload;
import com.mornfire.ymondf.mc.net.WindlessLyricPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public interface WindlessSkillFx {
    void lyric(ServerPlayer player, int line, int holdTicks);

    void fade(ServerPlayer player, float target, int ticks, int color);

    void shape(ServerPlayer player, int kind, Vec3 at, Vec3 to, int color, float size, int life,
               float param);

    void shake(ServerPlayer player, float intensity, int ticks);

    final class Holder {
        private static volatile WindlessSkillFx impl = new PayloadFx();

        public static void install(WindlessSkillFx value) {
            impl = value == null ? new PayloadFx() : value;
        }

        public static WindlessSkillFx get() {
            return impl;
        }

        private Holder() {
        }
    }

    final class PayloadFx implements WindlessSkillFx {
        @Override
        public void lyric(ServerPlayer player, int line, int holdTicks) {
            PacketDistributor.sendToPlayer(player, new WindlessLyricPayload(line, holdTicks));
        }

        @Override
        public void fade(ServerPlayer player, float target, int ticks, int color) {
            PacketDistributor.sendToPlayer(player, new FadePayload(target, ticks, color));
        }

        @Override
        public void shape(ServerPlayer player, int kind, Vec3 at, Vec3 to, int color, float size,
                          int life, float param) {
            PacketDistributor.sendToPlayer(player,
                    new SkillFxPayload(kind, at, to, color, size, life, param));
        }

        @Override
        public void shake(ServerPlayer player, float intensity, int ticks) {
            PacketDistributor.sendToPlayer(player, new ShakePayload(intensity, ticks));
        }
    }
}
