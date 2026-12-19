package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.ModPreludeEntities;
import com.mornfire.ymondf.mc.entity.NpcEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class NpcSpawner {
    private static final String[] IDS = {"npc_a", "npc_b", "npc_c"};
    private static final int SPAWN_OFFSET = 3;

    private static final Map<String, UUID> TRACKED = new HashMap<>();

    private static final Map<String, Long> COOLDOWN = new HashMap<>();
    private static final int CAVITY_FLOOR_MARGIN = 2;

    private static final int MAX_ROOF_THICKNESS = 8;
    private static final int COOLDOWN_TICKS = 600;

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKED.clear();
        COOLDOWN.clear();
    }

    static boolean ready(ServerLevel level, BlockPos at) {
        return level.areEntitiesLoaded(ChunkPos.asLong(at.offset(SPAWN_OFFSET, 0, SPAWN_OFFSET)));
    }

    static void place(ServerLevel level, int index, BlockPos at) {
        String id = IDS[index];
        int x = at.getX();
        int z = at.getZ();
        Long lastSpawn = COOLDOWN.get(id);
        if (lastSpawn != null && level.getGameTime() - lastSpawn < COOLDOWN_TICKS) {
            return;
        }
        UUID tracked = TRACKED.get(id);
        if (tracked != null) {
            boolean alive = !level.getEntitiesOfClass(NpcEntity.class, box(x, z),
                    npc -> npc.getUUID().equals(tracked)).isEmpty();
            if (alive) {
                return;
            }
            TRACKED.remove(id);
        }

        for (NpcEntity existing : level.getEntitiesOfClass(NpcEntity.class, box(x, z))) {
            if (id.equals(existing.npcId())) {
                TRACKED.put(id, existing.getUUID());
                return;
            }
        }
        int columnX = x + SPAWN_OFFSET;
        int columnZ = z + SPAWN_OFFSET;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, columnX, columnZ);
        int standY = stationStandY(level, columnX, columnZ, ground);
        NpcEntity npc = ModPreludeEntities.NPC.get().create(level);
        if (npc == null) {
            return;
        }
        npc.setPersistenceRequired();
        npc.setNpcId(id);
        npc.moveTo(columnX + 0.5D, standY, columnZ + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(npc);
        TRACKED.put(id, npc.getUUID());
        COOLDOWN.put(id, level.getGameTime());
        Player nearest = level.getNearestPlayer(x, 64.0D, z, 96.0D, false);
        if (nearest != null) {
            npc.getLookControl().setLookAt(nearest, 30.0F, 30.0F);
        }
    }

    private static net.minecraft.world.phys.AABB box(int x, int z) {
        return new net.minecraft.world.phys.AABB(
                x - 64, -64, z - 64, x + 64, 320, z + 64);
    }

    private static int stationStandY(ServerLevel level, int x, int z, int ground) {
        int minY = level.getMinBuildHeight() + CAVITY_FLOOR_MARGIN;
        int y = ground - 1;
        int roof = 0;
        while (y > minY && roof < MAX_ROOF_THICKNESS
                && !level.getBlockState(new BlockPos(x, y, z)).isAir()) {
            y--;
            roof++;
        }
        if (y <= minY || roof >= MAX_ROOF_THICKNESS) {
            return ground;
        }
        while (y > minY && level.getBlockState(new BlockPos(x, y, z)).isAir()) {
            y--;
        }
        if (y <= minY) {
            return ground;
        }
        return y + 1;
    }

    private NpcSpawner() {
    }
}
