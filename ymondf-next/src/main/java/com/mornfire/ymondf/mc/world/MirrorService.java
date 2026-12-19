package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.content.world.MirrorRegion;
import com.mornfire.ymondf.content.world.MirrorRegionCatalog;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import com.mornfire.ymondf.sim.mirror.MirrorPlanner;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 第三幕世界镜像化的执行层。
 *
 * <p>流程：世界 flag 变化 → 按区域规划每格要换的方块 → 分 tick 批量写入并快照原状态 →
 * flag 关闭时按快照回滚。分 tick 是为了避免一次性重写几万格造成卡顿。
 *
 * <p>模式（配置 {@code world.mirrorMode}）：
 * <ul>
 *   <li>{@code ambient}：只做天色/夜色变化，不动方块；</li>
 *   <li>{@code partial}（默认）：三处核对点换皮；</li>
 *   <li>{@code full}：核对点 + 井底通道深处一起换。</li>
 * </ul>
 */
public final class MirrorService {
    public static final String FLAG = MirrorRegionCatalog.DEFAULT_FLAG;
    public static final String MODE_OFF = "off";
    public static final String MODE_AMBIENT = "ambient";
    public static final String MODE_PARTIAL = "partial";
    public static final String MODE_FULL = "full";

    private static final Logger LOG = LoggerFactory.getLogger(MirrorService.class);
    private static final Deque<Job> JOBS = new ArrayDeque<>();
    private static TickScheduler scheduler;
    private static MirrorRegionCatalog catalog;

    private interface Job {
        /** 处理一个 tick；返回 true 表示完成。 */
        boolean step();
    }

    private static final class ApplyJob implements Job {
        private final ServerLevel level;
        private final MirrorRegion region;
        private final List<MirrorPlanner.Cell> cells;
        private final Map<BlockPos, BlockState> originals = new LinkedHashMap<>();
        private int index;

        private ApplyJob(ServerLevel level, MirrorRegion region, List<MirrorPlanner.Cell> cells) {
            this.level = level;
            this.region = region;
            this.cells = cells;
        }

        @Override
        public boolean step() {
            int budget = blocksPerTick();
            int processed = 0;
            while (index < cells.size() && processed < budget) {
                MirrorPlanner.Cell cell = cells.get(index++);
                processed++;
                BlockPos pos = new BlockPos(cell.x(), cell.y(), cell.z());
                if (!level.hasChunkAt(pos)) {
                    continue;
                }
                BlockState current = level.getBlockState(pos);
                String currentId = BuiltInRegistries.BLOCK.getKey(current.getBlock()).toString();
                if (!currentId.equals(cell.from())) {
                    continue;
                }
                BlockState replacement = resolveState(cell.to());
                if (replacement == null) {
                    continue;
                }
                originals.putIfAbsent(pos.immutable(), current);
                level.setBlock(pos, replacement, 2);
            }
            if (index < cells.size()) {
                return false;
            }
            MirrorData.get(level).markApplied(region.id(), level.dimension().location(),
                    originals, System.currentTimeMillis());
            LOG.info("[ymondf] 镜像区域已写入：{}（{} 格，锚点 {}）",
                    region.id(), originals.size(), region.anchor());
            return true;
        }
    }

    private static final class RestoreJob implements Job {
        private final ServerLevel level;
        private final String regionId;
        private final List<Map.Entry<BlockPos, BlockState>> entries;
        private int index;

        private RestoreJob(ServerLevel level, String regionId,
                           Map<BlockPos, BlockState> originals) {
            this.level = level;
            this.regionId = regionId;
            this.entries = new ArrayList<>(originals.entrySet());
        }

        @Override
        public boolean step() {
            int budget = blocksPerTick();
            int processed = 0;
            while (index < entries.size() && processed < budget) {
                Map.Entry<BlockPos, BlockState> entry = entries.get(index++);
                processed++;
                level.setBlock(entry.getKey(), entry.getValue(), 2);
            }
            if (index < entries.size()) {
                return false;
            }
            MirrorData.get(level).clear(regionId);
            LOG.info("[ymondf] 镜像区域已还原：{}（{} 格）", regionId, entries.size());
            return true;
        }
    }

    public static void init(TickScheduler tickScheduler, MirrorRegionCatalog regions) {
        scheduler = tickScheduler;
        catalog = regions;
        scheduler.every(1L, MirrorService::tick);
    }

    public static MirrorRegionCatalog catalog() {
        return catalog;
    }

    private static void tick() {
        Job job = JOBS.peek();
        while (job != null) {
            boolean done = job.step();
            if (!done) {
                return;
            }
            JOBS.poll();
            job = JOBS.peek();
        }
    }

    /** 世界 flag 变化时调用；{@code on=false} 表示撤销镜像。 */
    public static synchronized void setMirrored(ServerLevel level, boolean on) {
        if (!Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        String mode = mode();
        if (MODE_OFF.equals(mode)) {
            return;
        }
        if (on) {
            queueApply(level, mode);
        } else {
            queueRestore(level, mode);
        }
    }

    /** 每 100 tick 由事件层调用：flag 已置但快照缺失时补齐（例如从旧存档迁移过来）。 */
    public static synchronized void reconcile(ServerLevel level) {
        if (!Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        String mode = mode();
        if (MODE_OFF.equals(mode) || MODE_AMBIENT.equals(mode)) {
            return;
        }
        queueApply(level, mode);
    }

    private static void queueApply(ServerLevel level, String mode) {
        if (catalog == null) {
            return;
        }
        boolean full = MODE_FULL.equals(mode);
        for (MirrorRegion region : catalog.regions().values()) {
            if (!region.appliesIn(full) || MirrorData.get(level).isApplied(region.id())
                    || hasPendingApply(region.id())) {
                continue;
            }
            BlockPos origin = anchor(level, region);
            int minX = origin.getX() + region.offsetX();
            int minY = origin.getY() + region.offsetY();
            int minZ = origin.getZ() + region.offsetZ();
            if (!regionLoaded(level, minX, minZ, region.sizeX(), region.sizeZ())) {
                continue;
            }
            List<MirrorPlanner.Cell> cells = MirrorPlanner.plan(
                    minX,
                    minY,
                    minZ,
                    region.sizeX(), region.sizeY(), region.sizeZ(),
                    region.flipX(), region.replace(),
                    (x, y, z) -> BuiltInRegistries.BLOCK
                            .getKey(level.getBlockState(new BlockPos(x, y, z)).getBlock())
                            .toString());
            if (cells.isEmpty()) {
                MirrorData.get(level).markApplied(region.id(), level.dimension().location(),
                        Map.of(), System.currentTimeMillis());
                continue;
            }
            LOG.info("[ymondf] 镜像区域排队：{}（{} 格待写）", region.id(), cells.size());
            JOBS.addLast(new ApplyJob(level, region, cells));
        }
    }

    private static void queueRestore(ServerLevel level, String mode) {
        for (Map.Entry<String, MirrorData.Applied> entry : MirrorData.get(level).all().entrySet()) {
            MirrorData.Applied state = entry.getValue();
            if (!state.dimension().equals(level.dimension().location())) {
                continue;
            }
            if (state.originals().isEmpty()) {
                MirrorData.get(level).clear(entry.getKey());
                continue;
            }
            if (!hasPendingRestore(entry.getKey())) {
                JOBS.addLast(new RestoreJob(level, entry.getKey(), state.originals()));
            }
        }
    }

    private static boolean hasPendingApply(String regionId) {
        for (Job job : JOBS) {
            if (job instanceof ApplyJob apply && apply.region.id().equals(regionId)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasPendingRestore(String regionId) {
        for (Job job : JOBS) {
            if (job instanceof RestoreJob restore && restore.regionId.equals(regionId)) {
                return true;
            }
        }
        return false;
    }

    private static boolean regionLoaded(ServerLevel level, int minX, int minZ, int sizeX, int sizeZ) {
        int minChunkX = minX >> 4;
        int maxChunkX = (minX + sizeX - 1) >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = (minZ + sizeZ - 1) >> 4;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static BlockPos anchor(ServerLevel level, MirrorRegion region) {
        return SiteData.get(level).get(region.anchor());
    }

    private static BlockState resolveState(String blockId) {
        ResourceLocation id = ResourceLocation.tryParse(blockId);
        if (id == null) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block == null || block == Blocks.AIR) {
            return null;
        }
        return block.defaultBlockState();
    }

    public static String mode() {
        try {
            return YmondfConfig.MIRROR_MODE.get();
        } catch (IllegalStateException notLoaded) {
            return MODE_PARTIAL;
        }
    }

    public static int blocksPerTick() {
        try {
            return YmondfConfig.MIRROR_BLOCKS_PER_TICK.get();
        } catch (IllegalStateException notLoaded) {
            return 2048;
        }
    }

    public static int pendingJobs() {
        return JOBS.size();
    }

    private MirrorService() {
    }
}
