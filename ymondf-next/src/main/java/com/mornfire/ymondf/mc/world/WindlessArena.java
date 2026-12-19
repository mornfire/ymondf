package com.mornfire.ymondf.mc.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mornfire.ymondf.core.ModId;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class WindlessArena {
    public static final int SITE_X = 1180;
    public static final int SITE_Z = -960;

    public static final int ARENA_RADIUS = 34;

    public static final int SPREAD_RADIUS = 30;

    private static final ResourceLocation SPEC =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "windless/arena.json");

    private static final double DEFAULT_SURFACE = 64.0D;
    private static final double DEFAULT_VOID_DEPTH = 20.0D;
    private static final double DEFAULT_ENTRY_X = 0.0D;
    private static final double DEFAULT_ENTRY_Y = 72.0D;
    private static final double DEFAULT_ENTRY_Z = 0.0D;
    private static final float DEFAULT_ENTRY_YAW = 180.0F;
    private static final double DEFAULT_SPAWN_X = 0.0D;
    private static final double DEFAULT_SPAWN_Y = 78.0D;
    private static final double DEFAULT_SPAWN_Z = -6.0D;

    private static final double DEFAULT_PILLAR_RADIUS = 1.5D;
    private static final double DEFAULT_GUST_RADIUS = 3.0D;

    private static final Pillar[] FALLBACK_PILLARS = {
            new Pillar(5.54D, 7.09D, 2.4D, 14),
            new Pillar(-7.09D, 5.54D, 2.8D, 16),
            new Pillar(-5.54D, -7.09D, 2.2D, 15),
            new Pillar(7.09D, -5.54D, 2.6D, 13),
            new Pillar(15.59D, 7.94D, 3.0D, 22),
            new Pillar(-2.74D, 17.28D, 2.5D, 20),
            new Pillar(-17.28D, 2.74D, 2.9D, 24),
            new Pillar(-7.94D, -15.59D, 2.3D, 18),
            new Pillar(12.37D, -12.37D, 2.7D, 21),
            new Pillar(9.51D, 20.39D, 2.8D, 19),
            new Pillar(-16.46D, 15.34D, 2.1D, 12),
            new Pillar(-19.68D, -10.91D, 2.6D, 17),
            new Pillar(4.29D, -22.09D, 3.0D, 23),
            new Pillar(22.33D, -2.74D, 2.4D, 16),
    };

    private static final Gust[] FALLBACK_GUSTS = {
            new Gust(14.42D, 1.52D, 3.0D),
            new Gust(-7.25D, 12.56D, 3.0D),
            new Gust(0.0D, -14.5D, 3.0D),
    };

    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);

    private static final Map<ResourceKey<Level>, Integer> GROUND = new HashMap<>();

    private static final Set<ResourceKey<Level>> LOGGED = new HashSet<>();

    private static final int SPEC_TTL = 20;

    private static final Map<ResourceKey<Level>, CachedSpec> SPECS = new ConcurrentHashMap<>();

    public record Pillar(double x, double z, double radius, int height) {
    }

    public record Gust(double x, double z, double radius) {
    }

    public record Entry(double x, double y, double z, float yaw) {
    }

    public record Spawn(double x, double y, double z) {
    }

    public record Spec(int siteX, int siteZ, int radius, double surface, double voidDepth,
                       Entry entry, Spawn spawn, List<Pillar> pillars, List<Gust> gusts) {
    }

    private record CachedSpec(Spec spec, long expiresAt) {
    }

    public static int groundY(ServerLevel level) {
        ResourceKey<Level> key = level.dimension();
        Integer cached = GROUND.get(key);
        if (cached != null) {
            return cached;
        }

        Spec spec = spec(level);
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                spec.siteX(), spec.siteZ());
        GROUND.put(key, ground);
        return ground;
    }

    public static Spec spec(ServerLevel level) {
        long now = level.getGameTime();
        CachedSpec cached = SPECS.get(level.dimension());
        if (cached != null && now < cached.expiresAt()) {
            return cached.spec();
        }
        Spec fresh = readSpec(level);
        SPECS.put(level.dimension(), new CachedSpec(fresh, now + SPEC_TTL));
        return fresh;
    }

    private static Spec readSpec(ServerLevel level) {
        try {
            Resource resource = level.getServer().getResourceManager().getResource(SPEC).orElse(null);
            if (resource == null) {
                return builtIn();
            }
            JsonObject json;
            try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            }
            JsonObject site = object(json, "site");
            JsonObject entry = object(json, "entry");
            JsonObject spawn = object(json, "spawn");
            return new Spec(
                    (int) Math.round(number(site, "x", SITE_X)),
                    (int) Math.round(number(site, "z", SITE_Z)),
                    (int) Math.round(number(site, "radius", ARENA_RADIUS)),
                    number(site, "surface", DEFAULT_SURFACE),
                    number(site, "void_depth", DEFAULT_VOID_DEPTH),
                    new Entry(
                            number(entry, "x", DEFAULT_ENTRY_X),
                            number(entry, "y", DEFAULT_ENTRY_Y),
                            number(entry, "z", DEFAULT_ENTRY_Z),
                            (float) number(entry, "yaw", DEFAULT_ENTRY_YAW)),
                    new Spawn(
                            number(spawn, "x", DEFAULT_SPAWN_X),
                            number(spawn, "y", DEFAULT_SPAWN_Y),
                            number(spawn, "z", DEFAULT_SPAWN_Z)),
                    pillars(json),
                    gusts(json));
        } catch (Exception exception) {
            LOG.warn("[ymondf] windless arena spec unreadable, using built-in layout", exception);
            return builtIn();
        }
    }

    public static BlockPos bossSpawn(ServerLevel level) {
        Spec spec = spec(level);
        return offset(level, spec, spec.spawn().x(), spec.spawn().z(),
                spec.spawn().y() - spec.surface());
    }

    public static BlockPos entryPoint(ServerLevel level) {
        Spec spec = spec(level);
        return offset(level, spec, spec.entry().x(), spec.entry().z(),
                spec.entry().y() - spec.surface());
    }

    public static float entryYaw(ServerLevel level) {
        return spec(level).entry().yaw();
    }

    public static List<BlockPos> gustPoints(ServerLevel level) {
        int ground = groundY(level);
        Spec spec = spec(level);
        List<Gust> gusts = spec.gusts();

        if (gusts.size() < 6) {
            List<BlockPos> legacy = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                double angle = Math.PI * 2.0D * i / 6.0D;
                legacy.add(new BlockPos(spec.siteX() + (int) Math.round(Math.cos(angle) * 12.0D),
                        ground, spec.siteZ() + (int) Math.round(Math.sin(angle) * 12.0D)));
            }
            return List.copyOf(legacy);
        }
        List<BlockPos> points = new ArrayList<>();
        for (Gust gust : gusts) {
            points.add(new BlockPos(spec.siteX() + (int) Math.round(gust.x()), ground,
                    spec.siteZ() + (int) Math.round(gust.z())));
        }
        return List.copyOf(points);
    }

    private static BlockPos offset(ServerLevel level, Spec spec, double x, double z, double height) {
        return new BlockPos(spec.siteX() + (int) Math.round(x),
                groundY(level) + (int) Math.round(height),
                spec.siteZ() + (int) Math.round(z));
    }

    public static BlockPos spawnPoint(ServerLevel level, int x, int z) {
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new BlockPos(x, ground + 10, z);
    }

    public static BlockPos ensure(ServerLevel level, int centerX, int centerZ) {
        int ground = groundY(level);
        Spec spec = spec(level);
        logSpec(level, spec);

        int radius = spec.radius() > 0 ? spec.radius() : ARENA_RADIUS;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int distance = (int) Math.sqrt(dx * dx + dz * dz);
                BlockPos at = new BlockPos(centerX + dx, ground, centerZ + dz);
                if (distance >= radius - 4) {

                    level.setBlock(at.below(1), Blocks.STONE.defaultBlockState(), 2);
                    if (distance >= radius - 1) {
                        for (int y = 0; y < 3; y++) {
                            BlockPos wall = at.above(y);

                            ArenaMutationData.rememberWall(level, wall,
                                    Blocks.BARRIER.defaultBlockState());
                            level.setBlock(wall, Blocks.BARRIER.defaultBlockState(), 2);
                        }
                    }
                    continue;
                }
                level.setBlock(at.below(1), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 0; y < 4; y++) {
                    level.setBlock(at.above(y), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        for (Pillar pillar : spec.pillars()) {
            buildPillar(level, centerX + (int) Math.round(pillar.x()), ground,
                    centerZ + (int) Math.round(pillar.z()), pillar.radius(), pillar.height());
        }

        return offset(level, spec, spec.spawn().x(), spec.spawn().z(),
                spec.spawn().y() - spec.surface());
    }

    public static void retire(ServerLevel level) {
        ArenaMutationData.clearWalls(level);
        int ground = groundY(level);
        Spec spec = spec(level);
        int radius = spec.radius() > 0 ? spec.radius() : ARENA_RADIUS;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if ((int) Math.sqrt(dx * dx + dz * dz) < radius - 1) {
                    continue;
                }
                BlockPos at = new BlockPos(spec.siteX() + dx, ground, spec.siteZ() + dz);
                for (int y = 0; y < 3; y++) {
                    BlockPos wall = at.above(y);
                    if (level.getBlockState(wall).is(Blocks.BARRIER)) {
                        level.setBlock(wall, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private static void buildPillar(ServerLevel level, int x, int ground, int z,
                                    double radius, int height) {
        double effective = Math.max(0.5D, radius);
        int reach = (int) Math.floor(effective);
        int top = Math.max(1, height);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {

                if (dx * dx + dz * dz > effective * effective) {
                    continue;
                }
                for (int y = 0; y < top; y++) {
                    level.setBlock(new BlockPos(x + dx, ground + y, z + dz),
                            Blocks.STONE_BRICKS.defaultBlockState(), 3);
                }
            }
        }
    }

    private static List<Pillar> pillars(JsonObject json) {
        List<Pillar> result = new ArrayList<>();
        JsonElement element = json == null ? null : json.get("pillars");
        if (element != null && element.isJsonArray()) {
            for (JsonElement item : element.getAsJsonArray()) {
                if (!item.isJsonObject()) {
                    continue;
                }
                JsonObject pillar = item.getAsJsonObject();
                result.add(new Pillar(
                        number(pillar, "x", 0.0D),
                        number(pillar, "z", 0.0D),
                        number(pillar, "radius", DEFAULT_PILLAR_RADIUS),
                        (int) Math.round(number(pillar, "height", 12.0D))));
            }
        }
        return result.isEmpty() ? List.of(FALLBACK_PILLARS) : List.copyOf(result);
    }

    private static List<Gust> gusts(JsonObject json) {
        List<Gust> result = new ArrayList<>();
        JsonElement element = json == null ? null : json.get("gusts");
        if (element != null && element.isJsonArray()) {
            for (JsonElement item : element.getAsJsonArray()) {
                if (!item.isJsonObject()) {
                    continue;
                }
                JsonObject gust = item.getAsJsonObject();
                result.add(new Gust(
                        number(gust, "x", 0.0D),
                        number(gust, "z", 0.0D),
                        number(gust, "radius", DEFAULT_GUST_RADIUS)));
            }
        }
        return result.isEmpty() ? List.of(FALLBACK_GUSTS) : List.copyOf(result);
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement element = parent == null ? null : parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static double number(JsonObject object, String key, double fallback) {
        JsonElement element = object == null ? null : object.get(key);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isNumber()) {
            return fallback;
        }
        return element.getAsDouble();
    }

    private static final Spec BUILT_IN = new Spec(SITE_X, SITE_Z, ARENA_RADIUS, DEFAULT_SURFACE,
            DEFAULT_VOID_DEPTH,
            new Entry(DEFAULT_ENTRY_X, DEFAULT_ENTRY_Y, DEFAULT_ENTRY_Z, DEFAULT_ENTRY_YAW),
            new Spawn(DEFAULT_SPAWN_X, DEFAULT_SPAWN_Y, DEFAULT_SPAWN_Z),
            List.of(FALLBACK_PILLARS), List.of(FALLBACK_GUSTS));

    private static Spec builtIn() {
        return BUILT_IN;
    }

    private static void logSpec(ServerLevel level, Spec spec) {
        if (!LOGGED.add(level.dimension())) {
            return;
        }
        if (spec.siteX() != SITE_X || spec.siteZ() != SITE_Z) {
            LOG.info("[ymondf] 场地原点按 arena.json 的 site=({}, {}) 展开，内置常量是 ({}, {})",
                    spec.siteX(), spec.siteZ(), SITE_X, SITE_Z);
        }

        LOG.info("[ymondf] 无风场地规格：半径 {}，地表 {}（实测 {}），虚空深度 {}，柱 {} 根，风涌 {} 处",
                spec.radius(), spec.surface(), groundY(level), spec.voidDepth(),
                spec.pillars().size(), spec.gusts().size());
    }

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener((barrier, manager, prepProfiler, reloadProfiler, background, game) ->
                barrier.wait(null).thenRunAsync(SPECS::clear, game));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SPECS.clear();
        GROUND.clear();
        LOGGED.clear();
    }

    private WindlessArena() {
    }
}
