package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class ArenaBuilder {
    public static final ResourceLocation DIMENSION =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "moon_phase_arena");
    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, DIMENSION);

    public static final int MOON_X = -90;
    public static final int MOON_Y = 148;
    public static final int MOON_Z = 0;

    public static final ChunkPos MOON_CHUNK = new ChunkPos(MOON_X >> 4, MOON_Z >> 4);

    public static final int SURFACE_Y = 100;
    public static final int BASE_Y = SURFACE_Y - 1;

    public static final Vec3 CENTER = new Vec3(0.5D, SURFACE_Y + 1.0D, 0.5D);

    public static final double MOON_RENDER_SCALE = 5.0D;
    public static final double ARENA_EYE_Y = SURFACE_Y + 1.62D;

    public static final int FENCE_TOP = 320;

    private static final int FENCE_SECTORS = 8;

    public static final int PAD_TOP = 50;

    private static final int PAD_CHUNK_MIN = -64;
    private static final int PAD_CHUNK_MAX = 64;

    private static final double FENCE_INNER = 30.0D;
    private static final double FENCE_OUTER = 31.2D;

    public static Vec3 renderCenter(double moonX, double moonY, double moonZ) {
        return new Vec3(moonX * MOON_RENDER_SCALE,
                ARENA_EYE_Y + (moonY - ARENA_EYE_Y) * MOON_RENDER_SCALE,
                moonZ * MOON_RENDER_SCALE);
    }

    public static void padVoidChunk(ServerLevel level, ChunkPos chunk) {
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        if (minX < PAD_CHUNK_MIN || minX > PAD_CHUNK_MAX
                || minZ < PAD_CHUNK_MIN || minZ > PAD_CHUNK_MAX) {

            return;
        }
        BlockPos sentinel = new BlockPos(minX, 0, minZ);
        if (!level.getBlockState(sentinel).isAir()) {
            return;
        }
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                for (int y = 0; y <= PAD_TOP; y++) {
                    if (dx == 0 && dz == 0 && y == 0) {

                        continue;
                    }
                    BlockPos pos = new BlockPos(minX + dx, y, minZ + dz);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 2);
                    }
                }
            }
        }
        level.setBlock(sentinel, Blocks.BEDROCK.defaultBlockState(), 2);
    }

    public static void buildChunk(ServerLevel level, ChunkPos chunk) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        List<List<BlockPos>> fence = new ArrayList<>(FENCE_SECTORS);
        for (int sector = 0; sector < FENCE_SECTORS; sector++) {
            fence.add(new ArrayList<>());
        }
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = minX + dx;
                int z = minZ + dz;
                double radius = Math.sqrt((double) x * x + (double) z * z);
                if (radius > FENCE_OUTER) {
                    continue;
                }
                if (radius > FENCE_INNER) {
                    base(level, cursor, x, z);
                    BlockPos floorPos = cursor.set(x, SURFACE_Y, z);
                    BlockState floorState = surface(x, z, radius).defaultBlockState();
                    if (level.getBlockState(floorPos).is(Blocks.BARRIER)) {

                        level.setBlock(floorPos, floorState, 3);
                    } else {
                        place(level, floorPos, floorState);
                    }

                    fence.get(sectorOf(x, z)).add(new BlockPos(x, SURFACE_Y + 1, z));
                    continue;
                }
                base(level, cursor, x, z);
                place(level, cursor.set(x, SURFACE_Y, z), surface(x, z, radius).defaultBlockState());

                if (isPillar(x, z)) {
                    for (int y = SURFACE_Y + 1; y <= SURFACE_Y + 4; y++) {
                        placeQuiet(level, cursor.set(x, y, z),
                                Blocks.AMETHYST_BLOCK.defaultBlockState());
                    }
                    placeQuiet(level, cursor.set(x, SURFACE_Y + 5, z),
                            Blocks.SEA_LANTERN.defaultBlockState());
                }
            }
        }
        scheduleFence(level, fence);
    }

    private static int sectorOf(int x, int z) {
        double angle = Math.atan2(z, x) + Math.PI;
        int sector = (int) (angle / (Math.PI * 2.0D) * FENCE_SECTORS);
        return Math.min(FENCE_SECTORS - 1, Math.max(0, sector));
    }

    private static void scheduleFence(ServerLevel level, List<List<BlockPos>> fence) {
        TickScheduler scheduler = YmondfMod.services().get(TickScheduler.class);
        for (int sector = 0; sector < FENCE_SECTORS; sector++) {
            List<BlockPos> columns = fence.get(sector);
            if (columns.isEmpty()) {
                continue;
            }
            scheduler.after(sector + 1, () -> writeFence(level, columns));
        }
    }

    private static void writeFence(ServerLevel level, List<BlockPos> columns) {
        int top = Math.min(FENCE_TOP, level.getMaxBuildHeight()) - 1;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (BlockPos column : columns) {
            if (!level.isLoaded(column)) {
                continue;
            }
            for (int y = column.getY(); y <= top; y++) {
                placeQuiet(level, cursor.set(column.getX(), y, column.getZ()),
                        Blocks.BARRIER.defaultBlockState());
            }
        }
    }

    private static boolean isPillar(int x, int z) {
        int[][] positions = {{22, 0}, {-22, 0}, {0, 22}, {0, -22},
                {15, 15}, {-15, 15}, {15, -15}, {-15, -15}};
        for (int[] position : positions) {
            if (position[0] == x && position[1] == z) {
                return true;
            }
        }
        return false;
    }

    private static Block surface(int x, int z, double radius) {
        if (x == 0 && z < -4 && z > -30) {
            return Blocks.SMOOTH_QUARTZ;
        }
        if (radius <= 4.0D) {
            return Blocks.POLISHED_DEEPSLATE;
        }
        if (radius <= 13.0D) {
            return Blocks.STONE_BRICKS;
        }
        if (radius <= 24.0D) {
            return Blocks.POLISHED_ANDESITE;
        }
        return Blocks.POLISHED_DEEPSLATE;
    }

    private static void base(ServerLevel level, BlockPos.MutableBlockPos cursor, int x, int z) {
        for (int y = BASE_Y; y >= BASE_Y - 2; y--) {
            place(level, cursor.set(x, y, z), Blocks.DEEPSLATE.defaultBlockState());
        }
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, state, 3);
        }
    }

    private static void placeQuiet(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, state, 2);
        }
    }

    private ArenaBuilder() {
    }
}
