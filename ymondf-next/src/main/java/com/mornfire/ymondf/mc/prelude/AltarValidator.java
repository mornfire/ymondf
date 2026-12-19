package com.mornfire.ymondf.mc.prelude;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class AltarValidator {

    public static final int RADIUS = 4;

    private static final Set<Block> BASE = Set.of(
            Blocks.DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE);

    public record Result(boolean ok, Component reason, int missingDeepslate,
                         List<BlockPos> missingBlocks) {
    }

    public static Result validate(ServerLevel level, BlockPos lodestone) {
        int centerX = lodestone.getX();
        int centerY = lodestone.getY();
        int centerZ = lodestone.getZ();

        for (int x : new int[]{centerX - RADIUS, centerX + RADIUS}) {
            for (int z : new int[]{centerZ - RADIUS, centerZ + RADIUS}) {
                if (!level.isLoaded(new BlockPos(x, centerY, z))) {
                    return new Result(false, text("ymondf.altar.chunk_unloaded"), -1, List.of());
                }
            }
        }

        List<BlockPos> missing = new ArrayList<>();
        if (!level.getBlockState(lodestone).is(Blocks.LODESTONE)) {
            missing.add(lodestone);
            return new Result(false, text("ymondf.altar.center_not_lodestone"), 0,
                    List.copyOf(missing));
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int missingBase = 0;
        int baseY = centerY - 1;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                BlockPos pos = new BlockPos(centerX + dx, baseY, centerZ + dz);
                if (!BASE.contains(level.getBlockState(cursor.set(pos)).getBlock())) {
                    missingBase++;
                    missing.add(pos);
                }
            }
        }

        int missingCorner = 0;
        for (int sx : new int[]{-RADIUS, RADIUS}) {
            for (int sz : new int[]{-RADIUS, RADIUS}) {
                BlockPos pos = new BlockPos(centerX + sx, centerY, centerZ + sz);
                if (!level.getBlockState(cursor.set(pos)).is(Blocks.AMETHYST_BLOCK)) {
                    missingCorner++;
                    missing.add(pos);
                }
            }
        }

        if (missingBase > 0 && missingCorner > 0) {
            return new Result(false, Component.translatable("ymondf.altar.base_and_corners",
                    missingBase, missingCorner), missingBase, List.copyOf(missing));
        }
        if (missingBase > 0) {
            return new Result(false, Component.translatable("ymondf.altar.base_only",
                    missingBase), missingBase, List.copyOf(missing));
        }
        if (missingCorner > 0) {
            return new Result(false, Component.translatable("ymondf.altar.corners_only",
                    missingCorner), 0, List.copyOf(missing));
        }
        return new Result(true, text("ymondf.altar.ok"), 0, List.of());
    }

    private static Component text(String key) {
        return Component.translatable(key);
    }

    private AltarValidator() {
    }
}
