package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.sim.arena.ArenaRules;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class ArenaGuardEvents {

    private static final QuestObjectives.BlockPoint WIND_SITE =
            QuestObjectives.defaults().dropPoints().get("mw_34");

    private static final int FALLBACK_RADIUS = ArenaRules.SITE_HALF;

    private static final int GUARD_MARGIN = ArenaRules.SITE_HALF - WindlessArena.ARENA_RADIUS;

    private static final Map<ResourceKey<Level>, Guard> GUARDS = new HashMap<>();
    private static final Map<ResourceKey<Level>, ArenaRules.MechanicWindow> WINDOWS = new HashMap<>();
    private static final Map<ResourceKey<Level>, Integer> GROUND = new HashMap<>();

    private record Guard(int siteX, int siteZ, int radius, ArenaRules rules) {
        boolean covers(int x, int z) {
            double dx = x - siteX;
            double dz = z - siteZ;
            return dx * dx + dz * dz <= (double) radius * radius;
        }

        boolean protects(ArenaRules.WorldView world, int x, int y, int z) {
            return covers(x, z) && rules.protects(world, siteX, y, siteZ);
        }
    }

    public static boolean protects(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        return protects(level, pos.getX(), pos.getY(), pos.getZ());
    }

    public static boolean canWrite(ServerLevel level, BlockPos pos, BlockState next) {
        if (level == null || pos == null) {
            return false;
        }
        if (!protects(level, pos.getX(), pos.getY(), pos.getZ())) {
            return true;
        }

        Guard guard = guard(level);
        return guard.rules().canWrite(new World(level), guard.siteX(), pos.getY(), guard.siteZ(),
                kind(level.getBlockState(pos)), kind(next),
                window(level).isOpen(level.getGameTime()));
    }

    public static void withMechanicWrite(ServerLevel level, Runnable action) {
        if (level == null || action == null) {
            return;
        }
        window(level).openAt(level.getGameTime());
        action.run();
    }

    private static boolean protects(ServerLevel level, int x, int y, int z) {
        World world = new World(level);
        if (world.moonDimension()) {
            return true;
        }
        if (!world.overworld()) {
            return false;
        }
        return guard(level).protects(world, x, y, z);
    }

    private static boolean canBreak(ServerLevel level, BlockPos pos, ArenaRules.Kind state) {
        if (!protects(level, pos.getX(), pos.getY(), pos.getZ())) {
            return true;
        }
        Guard guard = guard(level);
        return guard.rules().canBreak(new World(level), guard.siteX(), pos.getY(), guard.siteZ(),
                state);
    }

    private static Guard guard(ServerLevel level) {
        return GUARDS.computeIfAbsent(level.dimension(), key -> build(level));
    }

    private static Guard build(ServerLevel level) {
        WindlessArena.Spec spec = specOf(level);
        if (spec == null) {

            return new Guard(WIND_SITE.x(), WIND_SITE.z(), FALLBACK_RADIUS,
                    new ArenaRules(WIND_SITE.x(), WIND_SITE.z()));
        }

        int radius = spec.radius() > 0 ? spec.radius() + GUARD_MARGIN : FALLBACK_RADIUS;
        return new Guard(spec.siteX(), spec.siteZ(), radius,
                new ArenaRules(spec.siteX(), spec.siteZ()));
    }

    private static WindlessArena.Spec specOf(ServerLevel level) {
        try {
            return WindlessArena.spec(level);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static ArenaRules.MechanicWindow window(ServerLevel level) {
        return WINDOWS.computeIfAbsent(level.dimension(), key -> new ArenaRules.MechanicWindow());
    }

    private static int groundY(ServerLevel level) {
        return GROUND.computeIfAbsent(level.dimension(), key -> {
            Guard guard = guard(level);
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    guard.siteX(), guard.siteZ());
        });
    }

    private static ArenaRules.Kind kind(BlockState state) {
        if (state == null || state.isAir()) {
            return ArenaRules.Kind.AIR;
        }
        if (state.is(Blocks.BARRIER)) {
            return ArenaRules.Kind.BARRIER;
        }
        if (state.is(Blocks.BEDROCK)) {
            return ArenaRules.Kind.BEDROCK;
        }
        if (state.is(Blocks.BLACK_WOOL)) {
            return ArenaRules.Kind.BLACK_WOOL;
        }
        if (state.is(Blocks.TINTED_GLASS)) {
            return ArenaRules.Kind.TINTED_GLASS;
        }
        if (state.is(Blocks.FIRE)) {
            return ArenaRules.Kind.FIRE;
        }
        if (state.is(Blocks.LAVA)) {
            return ArenaRules.Kind.LAVA;
        }
        return ArenaRules.Kind.OTHER;
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!canBreak(level, event.getPos(), kind(event.getState()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<BlockPos> affected = event.getAffectedBlocks();
        for (BlockPos pos : affected) {
            if (protects(level, pos.getX(), pos.getY(), pos.getZ())) {
                affected.clear();
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onMobGriefing(EntityMobGriefingEvent event) {
        Entity entity = event.getEntity();
        if (entity == null || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (protects(level, entity.blockPosition().getX(), entity.blockPosition().getY(),
                entity.blockPosition().getZ())) {
            event.setCanGrief(false);
        }
    }

    @SubscribeEvent
    public static void onLivingDestroyBlock(LivingDestroyBlockEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (protects(level, event.getPos().getX(), event.getPos().getY(),
                event.getPos().getZ())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!canWrite(level, event.getPos(), event.getPlacedBlock())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        GUARDS.clear();
        GROUND.clear();
        WINDOWS.clear();
    }

    private static final class World implements ArenaRules.WorldView {
        private final ServerLevel level;

        private World(ServerLevel level) {
            this.level = level;
        }

        @Override
        public boolean moonDimension() {
            return level.dimension().location().equals(ArenaBuilder.DIMENSION);
        }

        @Override
        public boolean overworld() {
            return level.dimension().equals(Level.OVERWORLD);
        }

        @Override
        public int groundY() {
            return ArenaGuardEvents.groundY(level);
        }

        @Override
        public int minBuildHeight() {
            return level.getMinBuildHeight();
        }
    }
}
