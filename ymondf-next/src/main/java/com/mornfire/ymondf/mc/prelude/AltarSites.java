package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.world.SiteData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class AltarSites {
    private static final int[][] NOMINAL = {
        {900, 0}, {-900, 0}, {0, 900}, {0, -900}, {760, -760}
    };
    private static final String[] KEYS = {
        "altar_1", "altar_2", "altar_3", "altar_4", "altar_5"
    };
    private static final int SEARCH = 96;
    private static final int SEARCH_STEP = 12;

    public static int count() {
        return NOMINAL.length;
    }

    public static BlockPos nominal(int index) {
        int[] site = NOMINAL[index];
        return new BlockPos(site[0], 0, site[1]);
    }

    public static BlockPos site(ServerLevel level, int index) {
        SiteData data = SiteData.get(level);
        return data.has(KEYS[index]) ? data.get(KEYS[index]) : null;
    }

    public static boolean nearAltar(ServerLevel level, BlockPos pos) {
        SiteData data = SiteData.get(level);
        for (int index = 0; index < NOMINAL.length; index++) {
            BlockPos reference = data.has(KEYS[index])
                    ? data.get(KEYS[index]) : nominal(index);
            double dx = pos.getX() - reference.getX();
            double dz = pos.getZ() - reference.getZ();
            if (dx * dx + dz * dz <= (double) SEARCH * SEARCH) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getChunk() instanceof LevelChunk chunk)
                || level.dimension() != Level.OVERWORLD) {
            return;
        }
        for (int index = 0; index < NOMINAL.length; index++) {
            if ((NOMINAL[index][0] >> 4) != chunk.getPos().x
                    || (NOMINAL[index][1] >> 4) != chunk.getPos().z) {
                continue;
            }
            ensure(level, index);
        }
    }

    private static void ensure(ServerLevel level, int index) {
        SiteData data = SiteData.get(level);
        String key = KEYS[index];
        BlockPos home = data.has(key) ? data.get(key) : null;
        if (home == null) {

            if (built(level, NOMINAL[index][0], NOMINAL[index][1])) {
                BlockPos legacy = new BlockPos(NOMINAL[index][0],
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                NOMINAL[index][0], NOMINAL[index][1]), NOMINAL[index][1]);
                data.put(key, legacy);
                return;
            }
            home = resolve(level, NOMINAL[index][0], NOMINAL[index][1]);
            if (home == null) {
                return;
            }
        }
        if (built(level, home.getX(), home.getZ())) {
            data.put(key, home);
            return;
        }
        build(level, home.getX(), home.getY(), home.getZ());
        data.put(key, home);
    }

    private static void build(ServerLevel level, int x, int y, int z) {
        for (int dx = -AltarValidator.RADIUS; dx <= AltarValidator.RADIUS; dx++) {
            for (int dz = -AltarValidator.RADIUS; dz <= AltarValidator.RADIUS; dz++) {
                flatten(level, new BlockPos(x + dx, y - 1, z + dz),
                        Blocks.DEEPSLATE.defaultBlockState());
                for (int dy = 0; dy <= 3; dy++) {
                    flatten(level, new BlockPos(x + dx, y + dy, z + dz),
                            Blocks.AIR.defaultBlockState());
                }
            }
        }
        int corner = AltarValidator.RADIUS;
        for (int dx : new int[]{-corner, corner}) {
            for (int dz : new int[]{-corner, corner}) {
                level.setBlock(new BlockPos(x + dx, y, z + dz),
                        Blocks.AMETHYST_BLOCK.defaultBlockState(), 3);
            }
        }
        level.setBlock(new BlockPos(x, y, z), Blocks.LODESTONE.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x, y - 1, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
    }

    private static void flatten(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) != null) {
            return;
        }
        level.setBlock(pos, state, 3);
    }

    public static boolean built(ServerLevel level, int x, int z) {
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        for (int y = ground + 4; y > ground - 24; y--) {
            if (y <= level.getMinBuildHeight()) {
                break;
            }
            if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.LODESTONE)) {
                return true;
            }
        }
        return false;
    }

    private static BlockPos resolve(ServerLevel level, int baseX, int baseZ) {
        for (int radius = 0; radius <= SEARCH; radius += SEARCH_STEP) {
            int steps = radius == 0 ? 1 : 8;
            for (int step = 0; step < steps; step++) {
                double angle = Math.PI * 2.0D * step / steps;
                int x = baseX + (int) Math.round(Math.cos(angle) * radius);
                int z = baseZ + (int) Math.round(Math.sin(angle) * radius);
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (ground <= level.getMinBuildHeight() + 8
                        || ground > level.getMaxBuildHeight() - 24) {
                    continue;
                }
                BlockState surface = level.getBlockState(new BlockPos(x, ground - 1, z));
                if (surface.is(Blocks.WATER) || surface.is(Blocks.LAVA)) {
                    continue;
                }
                return new BlockPos(x, ground, z);
            }
        }
        return null;
    }

    private AltarSites() {
    }
}
