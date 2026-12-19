package com.mornfire.ymondf.mc.prelude;

import com.mojang.brigadier.context.CommandContext;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.gmld.storystate.WorldState;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.AcolyteEntity;
import com.mornfire.ymondf.mc.entity.ModAcolyteEntities;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.world.SiteData;
import com.mornfire.ymondf.sim.archive.PageLedger;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 「幕间现场」：主世界里的一间记录室加一条走廊（结构由 B 线交付），
 * 三助祭站在里面，靠近时各演一段带子上的台词。
 *
 * <p>现场不靠剧情触发，玩家第一次走到 O=(500, -420) 附近就会被自动盖起来；
 * 盖好后三处演出点各触发一次，各自置一个旗标 {@code ymondf:interlude.stage.qi/lu/feng}。
 * 管理员也可以 {@code /ymondf interlude place} 直接放置，{@code status} 查看状态。
 */
@EventBusSubscriber(modid = ModId.MOD_ID)
public final class InterludeStage {

    private static final int NOMINAL_X = 500;
    private static final int NOMINAL_Z = -420;
    private static final int SEARCH = 96;
    private static final int COARSE_RANGE = SEARCH + 64;
    private static final int STAGE_HALF = 48;
    private static final double NEAR_RANGE = 64.0D;
    private static final double FOUND_RANGE = 48.0D;
    private static final double SCENE_RANGE = 6.5D;
    private static final int ACOLYTE_RETRY_TICKS = 20;

    public static final String SITE_KEY = "interlude_stage";
    public static final String BUILT_FLAG = "ymondf:interlude_stage_built";
    private static final String FOUND_FLAG = "ymondf:interlude_stage_found";

    private static final String ECHO_FLAG = "ymondf:interlude.echo.done";
    private static final String ECHO_DIALOGUE = "interlude_echo";
    private static final int FRAGMENT_FIRST = 317;
    private static final int FRAGMENT_LAST = 436;

    private static final String RECORD_TEMPLATE = "ymondf:interlude/overworld/record_room";
    private static final String WALK_TEMPLATE = "ymondf:interlude/overworld/vaulted_walk";
    private static final int[] RECORD_MIN = {-11, -2, -11};
    private static final int[] WALK_MIN = {-8, -2, 12};

    private static final String[] SCENE_FLAGS = {
        "ymondf:interlude.stage.qi", "ymondf:interlude.stage.lu", "ymondf:interlude.stage.feng"
    };
    private static final String[] SCENE_DIALOGUES = {
        "interlude_stage_qi", "interlude_stage_lu", "interlude_stage_feng"
    };
    private static final String[] SPEAKER_KEYS = {
        "ymondf.tape.speaker.acolyte_qi",
        "ymondf.tape.speaker.acolyte_lu",
        "ymondf.tape.speaker.acolyte_feng"
    };
    // 演出点相对 C=(O.x+0.5, O.y, O.z+0.5)：记录台 (0,0,-1)、廊口 (0,0,19)、廊尾 (0,0,37)
    private static final double[][] SCENE_POINTS = {
        {0.0D, 0.0D, -1.0D}, {0.0D, 0.0D, 19.0D}, {0.0D, 0.0D, 37.0D}
    };

    private static final Set<Integer> PENDING = ConcurrentHashMap.newKeySet();
    private static int tickCount;

    private InterludeStage() {
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        ChunkPos loaded = event.getChunk().getPos();
        int centerX = loaded.getMinBlockX() + 8;
        int centerZ = loaded.getMinBlockZ() + 8;
        int dx = centerX - NOMINAL_X;
        int dz = centerZ - NOMINAL_Z;
        if (dx * dx + dz * dz <= COARSE_RANGE * COARSE_RANGE) {
            PENDING.add(0);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        tickCount++;
        if (!PENDING.isEmpty()) {
            ServerLevel level = event.getServer().overworld();
            if (PENDING.remove(0) && !step(level)) {
                PENDING.add(0);
            }
            return;
        }
        if (tickCount % ACOLYTE_RETRY_TICKS != 0) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        SiteData sites = SiteData.get(level);
        if (!sites.has(SITE_KEY) || !WorldState.get(level).hasFlag(BUILT_FLAG)) {
            return;
        }
        BlockPos site = sites.get(SITE_KEY);
        if (stageLoaded(level, site)) {
            ensureAcolytes(level, site);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    private static boolean step(ServerLevel level) {
        SiteData sites = SiteData.get(level);
        boolean known = sites.has(SITE_KEY) && validSite(level, sites.get(SITE_KEY));
        if (!known && !areaLoaded(level, NOMINAL_X, NOMINAL_Z, 16)) {
            return false;
        }
        BlockPos site = known ? sites.get(SITE_KEY)
                : StationBuilder.resolveSite(level, NOMINAL_X, NOMINAL_Z);
        if (!validSite(level, site)) {
            return false;
        }
        if (!known) {
            sites.put(SITE_KEY, site);
        }
        if (!stageLoaded(level, site)) {
            return false;
        }
        if (!WorldState.get(level).hasFlag(BUILT_FLAG)) {
            place(level, site);
        }
        // 助祭由 onServerTick 的 20 tick 巡检补齐：区块刚载入时持久化实体还没进世界，
        // 立刻补人会重复生成，所以这里不补。
        return true;
    }

    /** 用原版 {@code /place template} 盖记录室与走廊，然后点出三助祭。可重复执行。 */
    public static void place(ServerLevel level, BlockPos site) {
        for (int cx = (site.getX() - 11) >> 4; cx <= (site.getX() + 11) >> 4; cx++) {
            for (int cz = (site.getZ() - 11) >> 4; cz <= (site.getZ() + 44) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        MinecraftServer server = level.getServer();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPermission(4);
        server.getCommands().performPrefixedCommand(source, "place template " + RECORD_TEMPLATE
                + " " + (site.getX() + RECORD_MIN[0]) + " " + (site.getY() + RECORD_MIN[1])
                + " " + (site.getZ() + RECORD_MIN[2]));
        server.getCommands().performPrefixedCommand(source, "place template " + WALK_TEMPLATE
                + " " + (site.getX() + WALK_MIN[0]) + " " + (site.getY() + WALK_MIN[1])
                + " " + (site.getZ() + WALK_MIN[2]));
        WorldState.get(level).setFlag(BUILT_FLAG, true);
    }

    private static void ensureAcolytes(ServerLevel level, BlockPos site) {
        ensureAcolyte(level, site, 0);
        ensureAcolyte(level, site, 1);
        ensureAcolyte(level, site, 2);
    }

    private static void ensureAcolyte(ServerLevel level, BlockPos site, int who) {
        double x = site.getX() + 0.5D + SCENE_POINTS[who][0];
        double y = site.getY();
        double z = site.getZ() + 0.5D + SCENE_POINTS[who][2];
        AABB box = new AABB(x - 2.5D, y - 1.0D, z - 2.5D, x + 2.5D, y + 4.0D, z + 2.5D);
        List<AcolyteEntity> present = level.getEntitiesOfClass(AcolyteEntity.class, box,
                AcolyteEntity::isAlive);
        if (!present.isEmpty()) {
            return;
        }
        EntityType<AcolyteEntity> type = switch (who) {
            case 0 -> ModAcolyteEntities.QI.get();
            case 1 -> ModAcolyteEntities.LU.get();
            default -> ModAcolyteEntities.FENG.get();
        };
        AcolyteEntity acolyte = type.create(level);
        if (acolyte == null) {
            return;
        }
        acolyte.moveTo(x, y, z, 180.0F, 0.0F);
        acolyte.setCustomName(Component.translatable(SPEAKER_KEYS[who]));
        acolyte.setPersistenceRequired();
        level.addFreshEntity(acolyte);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        SiteData sites = SiteData.get(level);
        if (!sites.has(SITE_KEY) || !validSite(level, sites.get(SITE_KEY))) {
            return;
        }
        BlockPos site = sites.get(SITE_KEY);
        double centerX = site.getX() + 0.5D;
        double centerZ = site.getZ() + 0.5D;
        double dx = player.getX() - centerX;
        double dz = player.getZ() - centerZ;
        if (dx * dx + dz * dz > NEAR_RANGE * NEAR_RANGE) {
            return;
        }
        if (!WorldState.get(level).hasFlag(BUILT_FLAG)) {
            PENDING.add(0);
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(FOUND_FLAG) && dx * dx + dz * dz <= FOUND_RANGE * FOUND_RANGE) {
            flags.set(FOUND_FLAG, true);
            player.displayClientMessage(
                    Component.translatable("ymondf.interlude.stage.found"), false);
        }
        if (Dialogues.isTalking(player)) {
            return;
        }
        if (Math.abs(player.getY() - site.getY()) > 5.0D) {
            return;
        }
        if (!flags.has(ECHO_FLAG) && allFragmentsArchived(player)) {
            Dialogues.start(player, ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                    ECHO_DIALOGUE));
            return;
        }
        for (int who = 0; who < SCENE_POINTS.length; who++) {
            if (flags.has(SCENE_FLAGS[who])) {
                continue;
            }
            double px = centerX + SCENE_POINTS[who][0];
            double pz = centerZ + SCENE_POINTS[who][2];
            double sx = player.getX() - px;
            double sz = player.getZ() - pz;
            if (sx * sx + sz * sz > SCENE_RANGE * SCENE_RANGE) {
                continue;
            }
            ResourceLocation dialogue = ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                    SCENE_DIALOGUES[who]);
            if (Dialogues.start(player, dialogue)) {
                return;
            }
        }
    }

    /** {@code /ymondf interlude place}：强制重新放置并补上助祭。 */
    public static int placeCommand(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getServer().overworld();
        SiteData sites = SiteData.get(level);
        BlockPos site = sites.has(SITE_KEY) ? sites.get(SITE_KEY) : null;
        if (site == null || !validSite(level, site)) {
            // 未加载区块的高度图会返回世界最低点，必须先把搜索范围载入再解析。
            loadAround(level, NOMINAL_X, NOMINAL_Z, SEARCH + 8);
            site = StationBuilder.resolveSite(level, NOMINAL_X, NOMINAL_Z);
        }
        if (!validSite(level, site)) {
            final BlockPos bad = site;
            source.sendFailure(Component.literal("[ymondf] 幕间现场定位失败：解析到 ("
                    + bad.getX() + ", " + bad.getY() + ", " + bad.getZ()
                    + ")，请确认 O=(" + NOMINAL_X + ", " + NOMINAL_Z + ") 附近地形可用"));
            return 0;
        }
        final BlockPos chosen = site;
        sites.put(SITE_KEY, chosen);
        WorldState.get(level).setFlag(BUILT_FLAG, false);
        place(level, chosen);
        source.sendSuccess(() -> Component.literal("[ymondf] 已放置幕间现场：O=("
                + chosen.getX() + ", " + chosen.getY() + ", " + chosen.getZ()
                + ")，记录室最小角 (" + (chosen.getX() - 11) + ", " + (chosen.getY() - 2)
                + ", " + (chosen.getZ() - 11) + ")，走廊最小角 (" + (chosen.getX() - 8)
                + ", " + (chosen.getY() - 2) + ", " + (chosen.getZ() + 12) + ")"), true);
        return 1;
    }

    /** {@code /ymondf interlude status}：打印现场坐标、是否已放置、助祭数量。 */
    public static int statusCommand(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getServer().overworld();
        SiteData sites = SiteData.get(level);
        boolean known = sites.has(SITE_KEY) && validSite(level, sites.get(SITE_KEY));
        BlockPos site = known ? sites.get(SITE_KEY) : new BlockPos(NOMINAL_X, 0, NOMINAL_Z);
        boolean built = WorldState.get(level).hasFlag(BUILT_FLAG);
        int acolytes = 0;
        if (known) {
            AABB area = new AABB(site.getX() - 12, site.getY() - 4, site.getZ() - 12,
                    site.getX() + 12, site.getY() + 8, site.getZ() + 46);
            acolytes = level.getEntitiesOfClass(AcolyteEntity.class, area,
                    AcolyteEntity::isAlive).size();
        }
        final String message = "[ymondf] 幕间现场："
                + (known ? "O=(" + site.getX() + ", " + site.getY() + ", " + site.getZ() + ")"
                        : "未定位（玩家靠近或执行 place）")
                + "，已放置=" + built + "，助祭=" + acolytes;
        source.sendSuccess(() -> Component.literal(message), false);
        return built ? 1 : 0;
    }

    private static boolean validSite(ServerLevel level, BlockPos site) {
        return site.getY() > level.getMinBuildHeight() + 8
                && site.getY() < level.getMaxBuildHeight() - 24;
    }

    /** 强载以 (x,z) 为中心、半径 radius 格内的区块，避免未加载高度图返回 −64。 */
    private static void loadAround(ServerLevel level, int x, int z, int radius) {
        for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) {
            for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
    }

    /** 回响：一百二十页幕间残页（#317–#436）全部归档后，回到现场再听一次收尾。 */
    private static boolean allFragmentsArchived(ServerPlayer player) {
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        for (int number = FRAGMENT_FIRST; number <= FRAGMENT_LAST; number++) {
            if (!ledger.archived(number)) {
                return false;
            }
        }
        return true;
    }

    private static boolean stageLoaded(ServerLevel level, BlockPos site) {
        for (int cx = (site.getX() - 11) >> 4; cx <= (site.getX() + 11) >> 4; cx++) {
            for (int cz = (site.getZ() - 11) >> 4; cz <= (site.getZ() + 44) >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean areaLoaded(ServerLevel level, int x, int z, int radius) {
        for (int chunkX = (x - radius) >> 4; chunkX <= (x + radius) >> 4; chunkX++) {
            for (int chunkZ = (z - radius) >> 4; chunkZ <= (z + radius) >> 4; chunkZ++) {
                if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
