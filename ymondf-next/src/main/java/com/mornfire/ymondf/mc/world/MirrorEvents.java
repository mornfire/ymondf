package com.mornfire.ymondf.mc.world;

import com.mornfire.gmld.storystate.FlagScope;
import com.mornfire.gmld.storystate.WorldState;
import com.mornfire.gmld.storystate.event.StoryFlagChangedEvent;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 第三幕世界表现的事件层：把世界 flag 接到镜像化执行器，并负责「夜晚变长」。
 *
 * <p>不在这里做方块写入，只做状态判断；实际改方块在 {@link MirrorService}。
 */
@EventBusSubscriber(modid = ModId.MOD_ID)
public final class MirrorEvents {
    private static final int RECONCILE_INTERVAL = 200;
    private static long nightTicks;

    @SubscribeEvent
    public static void onWorldFlagChanged(StoryFlagChangedEvent event) {
        if (event.getScope() != FlagScope.WORLD || !MirrorService.FLAG.equals(event.getFlag())) {
            return;
        }
        if (event.getLevel() instanceof ServerLevel level) {
            MirrorService.setMirrored(level, event.getNewValue());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        boolean mirrored = WorldState.get(server).hasFlag(MirrorService.FLAG);
        if (!mirrored) {
            nightTicks = 0L;
            return;
        }
        if (MirrorService.MODE_OFF.equals(MirrorService.mode())) {
            return;
        }
        stretchNight(overworld);
        if (server.getTickCount() % RECONCILE_INTERVAL == 0) {
            MirrorService.reconcile(overworld);
        }
    }

    /** 按 {@code world.mirrorNightStretch} 把夜晚拉长（1 = 原版，2 = 两倍，最多 4 倍）。 */
    private static void stretchNight(ServerLevel overworld) {
        int factor = nightStretch();
        if (factor <= 1) {
            return;
        }
        long dayTime = overworld.getDayTime();
        long timeOfDay = Math.floorMod(dayTime, 24000L);
        if (timeOfDay < 13000L || timeOfDay >= 23000L) {
            nightTicks = 0L;
            return;
        }
        nightTicks++;
        if (nightTicks % 20L != 0L) {
            return;
        }
        long compensation = Math.round(20.0D * (factor - 1.0D) / factor);
        if (compensation > 0L) {
            overworld.setDayTime(dayTime - compensation);
        }
    }

    public static int nightStretch() {
        try {
            return YmondfConfig.MIRROR_NIGHT_STRETCH.get();
        } catch (IllegalStateException notLoaded) {
            return 1;
        }
    }

    private MirrorEvents() {
    }
}
