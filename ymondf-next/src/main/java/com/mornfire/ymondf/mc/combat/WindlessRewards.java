package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.ArchiveLedger;
import com.mornfire.ymondf.sim.quest.QuestBoard;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;

public final class WindlessRewards {
    public static final String FLAG_WINDLESS_DONE = ArchiveLedger.FLAG_WINDLESS_DEFEATED;
    public static final String FLAG_MOON_DONE = ArchiveLedger.FLAG_MOON_DEFEATED;

    public static final double RADIUS = 64.0D;
    private static final String QUEST_WINDLESS = "mw_40";

    public static void markWindlessDefeated(ServerLevel level, DamageSource source, QuestCatalog quests) {
        if (!(source.getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        List<ServerPlayer> nearby = level.getEntitiesOfClass(ServerPlayer.class,
                killer.getBoundingBox().inflate(RADIUS), player -> !player.isSpectator());
        for (ServerPlayer player : nearby) {
            StoryProgressFlags flags = StoryProgressFlags.of(player);

            if (quests != null) {
                new QuestBoard(quests, flags).complete(QUEST_WINDLESS);
            }
            if (!flags.claim(FLAG_WINDLESS_DONE)) {
                continue;
            }
            ItemStack vane = new ItemStack(ModItems.WIND_VANE.get());
            if (!player.getInventory().add(vane)) {
                player.drop(vane, false);
            }
            player.displayClientMessage(Component.translatable("ymondf.windless.disperse"), false);
            player.displayClientMessage(
                    Component.translatable("ymondf.dossier.line.parts", 2), false);
        }
    }

    public static void markMoonDefeated(ServerPlayer player) {
        StoryProgressFlags.of(player).claim(FLAG_MOON_DONE);
    }

    private WindlessRewards() {
    }
}
