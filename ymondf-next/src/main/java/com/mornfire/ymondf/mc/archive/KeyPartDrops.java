package com.mornfire.ymondf.mc.archive;

import com.mornfire.ymondf.mc.combat.MoonDefeatedEvent;
import com.mornfire.ymondf.mc.entity.MoonEntity;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * 密钥部件掉落（设计 04/09：「每个精英掉一件部件」）。
 *
 * <p>本版先接通已经存在的三处来源：</p>
 * <ul>
 *     <li>月神（{@link MoonEntity}）→ 月相盘（{@code M7K}）</li>
 *     <li>无风（{@link WindlessEntity}）→ 无风（{@code W5S}）</li>
 * </ul>
 *
 * <p>守门者（{@code G4T}）、报信者（{@code H9D}）、命名者（{@code N3R}）三只精英由
 * {@link com.mornfire.ymondf.mc.entity.EliteEntity#die} 自己结算掉落，不经过这里。
 * 此处只保留两个 Boss 的部件，掉落采用「背包里还没有这一段才掉」的规则，避免重复刷取。</p>
 */
@EventBusSubscriber(modid = "ymondf")
public final class KeyPartDrops {

    private KeyPartDrops() {
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        int part = partFor(event.getEntity());
        if (part < 0) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)
                || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().stream()
                .filter(candidate -> candidate.level() == level)
                .filter(candidate -> candidate.distanceToSqr(mob) <= 64.0D * 64.0D)
                .min((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob)))
                .orElse(null);
        if (player == null || CredentialParts.present(player)[part]) {
            return;
        }
        CredentialParts.grant(player, part);
    }

    @SubscribeEvent
    public static void onMoonDefeated(MoonDefeatedEvent event) {
        MoonEntity moon = event.getMoon();
        if (!(moon.level() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && !CredentialParts.present(player)[0]) {
                CredentialParts.grant(player, 0);
            }
        }
    }

    private static int partFor(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof MoonEntity) {
            return 0;
        }
        if (entity instanceof WindlessEntity) {
            return 4;
        }
        return -1;
    }
}
