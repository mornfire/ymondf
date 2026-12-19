package com.mornfire.ymondf.mc.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestLine;
import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.quest.QuestBoard;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class QuestSpawn {
    private record Spawn(String questId, Supplier<EntityType<?>> type, int count, double radius) {
    }

    private static final List<Spawn> CONFIG = List.of(
            new Spawn("mw_21", () -> EntityType.HUSK, 6, 12.0D),
            new Spawn("mw_23", () -> EntityType.PHANTOM, 8, 16.0D),
            new Spawn("mw_25", () -> EntityType.BREEZE, 4, 14.0D),
            new Spawn("mw_27", () -> EntityType.VEX, 5, 12.0D),
            new Spawn("mw_29", () -> EntityType.STRAY, 7, 14.0D),
            new Spawn("mw_31", () -> EntityType.HUSK, 6, 12.0D),
            new Spawn("mw_33", () -> EntityType.BREEZE, 8, 18.0D),
            new Spawn("mw_35", () -> EntityType.STRAY, 5, 12.0D),
            new Spawn("mw_38", () -> EntityType.VEX, 6, 16.0D));

    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);
    private static final int CHECK_TICKS = 100;

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        QuestObjectives objectives = QuestObjectives.defaults();
        for (Spawn spawn : CONFIG) {
            QuestObjectives.KillTarget target = objectives.killTargets().get(spawn.questId());
            if (target == null) {
                LOG.warn("[ymondf] 任务刷怪 {} 在目标表里没有击杀要求", spawn.questId());
            } else if (target.count() > spawn.count()) {
                LOG.warn("[ymondf] 任务 {} 刷 {} 只但要求击杀 {} 只，检查 QuestSpawn.CONFIG 与 "
                        + "QuestObjectives 的数值", spawn.questId(), spawn.count(), target.count());
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_TICKS != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        QuestCatalog quests = YmondfMod.services().find(QuestCatalog.class).orElse(null);
        if (quests == null) {
            return;
        }
        QuestBoard board = new QuestBoard(quests, StoryProgressFlags.of(player));
        for (Spawn spawn : CONFIG) {
            if (board.isDone(spawn.questId())) {
                continue;
            }
            QuestLine quest = quests.quest(spawn.questId()).orElse(null);
            if (quest == null || !board.hasAll(quest)) {
                continue;
            }

            long nearby = level.getEntities(spawn.type().get(),
                    player.getBoundingBox().inflate(spawn.radius() + 8.0D), mob -> true).size();
            if (nearby >= spawn.count()) {
                continue;
            }
            spawn(level, player, spawn, (int) (spawn.count() - nearby));
        }
    }

    private static void spawn(ServerLevel level, ServerPlayer player, Spawn spawn, int amount) {
        for (int index = 0; index < amount; index++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double distance = 8.0D + level.random.nextDouble() * spawn.radius();
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;

            double y = player.getY();
            Mob mob = (Mob) spawn.type().get().create(level);
            if (mob == null) {
                continue;
            }
            mob.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0.0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)),
                    MobSpawnType.TRIGGERED, null);
            level.addFreshEntity(mob);
        }
    }

    private QuestSpawn() {
    }
}
