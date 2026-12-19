package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.core.ModId;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class WellBuilder {
    public static final int NOMINAL_X = 420;
    public static final int NOMINAL_Z = -380;
    private static final String KEY = "well";
    private static final int DEPTH = 7;
    private static final int SEARCH_RADIUS = 40;
    private static final int SEARCH_STEP = 8;
    private static final AtomicBoolean PENDING = new AtomicBoolean();

    public static BlockPos resolved(ServerLevel level) {
        SiteData data = SiteData.get(level);
        return data.has(KEY) ? data.get(KEY) : new BlockPos(NOMINAL_X, 0, NOMINAL_Z);
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        ChunkPos loaded = event.getChunk().getPos();
        if (Math.abs(loaded.x - (NOMINAL_X >> 4)) <= 3 && Math.abs(loaded.z - (NOMINAL_Z >> 4)) <= 3) {
            PENDING.set(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.compareAndSet(true, false)) {
            ensure(event.getServer().overworld());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.set(false);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (player.tickCount % 40 != 0) {
            return;
        }
        double dx = player.getX() - NOMINAL_X;
        double dz = player.getZ() - NOMINAL_Z;
        if (dx * dx + dz * dz <= 64.0D * 64.0D) {
            ensure(level);
        }
    }

    private static void ensure(ServerLevel level) {
        SiteData data = SiteData.get(level);
        if (data.has(KEY)) {
            BlockPos known = data.get(KEY);
            if (level.getChunkSource().getChunkNow(known.getX() >> 4, known.getZ() >> 4) == null
                    || level.getBlockState(known.below(DEPTH)).is(Blocks.CHISELED_STONE_BRICKS)) {
                return;
            }
        }
        BlockPos existing = findBuilt(level);
        if (existing != null) {
            data.put(KEY, existing);
            return;
        }
        BlockPos site = resolveSite(level);
        if (site == null) {
            return;
        }
        data.put(KEY, site);
        build(level, site.getX(), site.getZ(), site.getY());
    }

    private static BlockPos findBuilt(ServerLevel level) {
        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx += SEARCH_STEP) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz += SEARCH_STEP) {
                int x = NOMINAL_X + dx;
                int z = NOMINAL_Z + dz;
                if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                    continue;
                }
                for (int y = level.getMaxBuildHeight() - 1; y > level.getMinBuildHeight(); y--) {
                    if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.CHISELED_STONE_BRICKS)) {
                        return new BlockPos(x, y + DEPTH, z);
                    }
                }
            }
        }
        return null;
    }

    private static BlockPos resolveSite(ServerLevel level) {
        for (int radius = 0; radius <= SEARCH_RADIUS; radius += SEARCH_STEP) {
            int steps = radius == 0 ? 1 : 8;
            for (int step = 0; step < steps; step++) {
                double angle = (Math.PI * 2.0 / steps) * step;
                int x = NOMINAL_X + (int) Math.round(Math.cos(angle) * radius);
                int z = NOMINAL_Z + (int) Math.round(Math.sin(angle) * radius);
                if (!level.hasChunksAt(x - 2, z - 2, x + 2, z + 2)) {
                    continue;
                }
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (ground <= level.getMinBuildHeight() + DEPTH + 4
                        || ground >= level.getMaxBuildHeight() - 10) {
                    continue;
                }
                BlockPos surface = new BlockPos(x, ground - 1, z);
                if (!level.getFluidState(surface).isEmpty()
                        || level.getBlockState(surface).is(Blocks.WATER)
                        || level.getBlockState(surface).is(Blocks.LAVA)) {
                    continue;
                }
                boolean flat = true;
                for (int[] offset : new int[][]{{-2, 0}, {2, 0}, {0, -2}, {0, 2}}) {
                    int neighbour = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            x + offset[0], z + offset[1]);
                    if (Math.abs(neighbour - ground) > 3) {
                        flat = false;
                        break;
                    }
                }
                if (flat) {
                    return new BlockPos(x, ground, z);
                }
            }
        }
        return null;
    }

    private static final int[][] RING = {
        {-2, -2}, {-1, -2}, {0, -2}, {1, -2}, {2, -2},
        {-2, -1}, {2, -1}, {-2, 0}, {2, 0}, {-2, 1}, {2, 1},
        {-2, 2}, {-1, 2}, {0, 2}, {1, 2}, {2, 2}
    };

    private static void build(ServerLevel level, int x, int z, int ground) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(cursor.set(x + dx, ground - DEPTH, z + dz).immutable(),
                        Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 3);
            }
        }

        for (int y = ground - DEPTH + 1; y <= ground - 1; y++) {
            for (int[] offset : RING) {
                level.setBlock(cursor.set(x + offset[0], y, z + offset[1]).immutable(),
                        (y <= ground - 3 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE)
                                .defaultBlockState(), 3);
            }
        }

        for (int y = ground - DEPTH + 1; y <= ground - 2; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(cursor.set(x + dx, y, z + dz).immutable(),
                            Blocks.WATER.defaultBlockState(), 3);
                }
            }
        }

        for (int y = ground - 1; y <= ground + 6; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    level.setBlock(cursor.set(x + dx, y, z + dz).immutable(),
                            Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        for (int[] offset : RING) {
            boolean mossy = level.random.nextInt(3) == 0;
            level.setBlock(cursor.set(x + offset[0], ground, z + offset[1]).immutable(),
                    (mossy ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), 3);
        }
        for (int[] offset : RING) {
            boolean mossy = level.random.nextInt(4) == 0;
            level.setBlock(cursor.set(x + offset[0], ground + 1, z + offset[1]).immutable(),
                    (mossy ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), 3);
        }

        for (int dz = -1; dz <= 1; dz++) {
            level.setBlock(cursor.set(x + 2, ground + 1, z + dz).immutable(),
                    Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
        }
        for (int[] offset : RING) {
            boolean gap = offset[0] == 2 && Math.abs(offset[1]) <= 1;
            if (gap) {
                continue;
            }
            if (offset[0] == 0 && Math.abs(offset[1]) == 2) {
                level.setBlock(cursor.set(x + offset[0], ground + 2, z + offset[1]).immutable(),
                        Blocks.OAK_FENCE.defaultBlockState(), 3);
                level.setBlock(cursor.set(x + offset[0], ground + 3, z + offset[1]).immutable(),
                        Blocks.OAK_LOG.defaultBlockState(), 3);
                level.setBlock(cursor.set(x + offset[0], ground + 4, z + offset[1]).immutable(),
                        Blocks.OAK_LOG.defaultBlockState(), 3);
                continue;
            }
            level.setBlock(cursor.set(x + offset[0], ground + 2, z + offset[1]).immutable(),
                    Blocks.OAK_FENCE.defaultBlockState(), 3);
        }

        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(cursor.set(x + dx, ground + 4, z).immutable(),
                    Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(cursor.set(x + dx, ground + 5, z).immutable(),
                    Blocks.OAK_SLAB.defaultBlockState(), 3);
        }
        level.setBlock(cursor.set(x, ground + 3, z).immutable(),
                Blocks.LANTERN.defaultBlockState(), 3);
    }

    private WellBuilder() {
    }
}
