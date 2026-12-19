package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.mc.world.SiteData;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class StationBuilder {

    private static final int[][] SITES = {{280, -260}, {340, 300}, {-320, 120}};
    private static final String[] KEYS = {"station_a", "station_b", "station_c"};
    private static final Set<Integer> PENDING = ConcurrentHashMap.newKeySet();
    private static final int LEGACY_RADIUS = 16;
    private static final int SITE_SEARCH = 96;
    private static final int SITE_SEARCH_STEP = 8;
    private static final int COARSE_RANGE = SITE_SEARCH + 32;
    private static final int HALF = 4;
    private static final int CELLAR_HALF = 2;
    private static final int CELLAR_DEPTH = 3;
    private static final double NOTICE_RANGE = 48.0D;
    private static final String FLAG_STATIONS = "ymondf:prelude_stations";

    private static final int[][] PAGES = {{109, 110, 111}, {112, 113, 114}, {115, 116, 109}};
    private static final int[] SHARDS = {4, 5, 3};
    private static final String[][] LOGS = {
        {"ymondf.prelude.log.a.title", "ymondf.prelude.log.a.body"},
        {"ymondf.prelude.log.b.title", "ymondf.prelude.log.b.body"},
        {"ymondf.prelude.log.c.title", "ymondf.prelude.log.c.body"}
    };
    private static final String[] LOG_TITLES = {"LOG-A", "LOG-B", "LOG-C"};

    private static final String[][] SEALED = {{"a1", "a2"}, {"b1", "b2"}, {"c1"}};

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        ChunkPos loaded = event.getChunk().getPos();
        int centerX = loaded.getMinBlockX() + 8;
        int centerZ = loaded.getMinBlockZ() + 8;
        for (int index = 0; index < SITES.length; index++) {
            int dx = centerX - SITES[index][0];
            int dz = centerZ - SITES[index][1];
            if (dx * dx + dz * dz <= COARSE_RANGE * COARSE_RANGE) {
                PENDING.add(index);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        SiteData sites = SiteData.get(level);
        for (int index = 0; index < SITES.length; index++) {
            if (!PENDING.remove(index)) {
                continue;
            }
            boolean known = sites.has(KEYS[index]);
            if (!known && !areaLoaded(level, SITES[index][0], SITES[index][1], LEGACY_RADIUS)) {
                PENDING.add(index);
                continue;
            }
            BlockPos site = known ? sites.get(KEYS[index]) : adoptOrResolve(level, index);
            if (!areaLoaded(level, site.getX(), site.getZ(), HALF + 1)) {
                PENDING.add(index);
                continue;
            }
            if (!known) {
                sites.put(KEYS[index], site);
            }
            if (!NpcSpawner.ready(level, site)) {
                PENDING.add(index);
                continue;
            }
            if (ensure(level, index, sites)) {
                NpcSpawner.place(level, index, site);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    public static BlockPos resolveSite(ServerLevel level, int baseX, int baseZ) {
        for (int radius = 0; radius <= SITE_SEARCH; radius += SITE_SEARCH_STEP) {
            int steps = radius == 0 ? 1 : 8;
            for (int step = 0; step < steps; step++) {
                double angle = Math.PI * 2.0D * step / steps;
                int x = baseX + (int) Math.round(Math.cos(angle) * radius);
                int z = baseZ + (int) Math.round(Math.sin(angle) * radius);
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (ground <= level.getMinBuildHeight() + CELLAR_DEPTH + 2
                        || ground >= level.getMaxBuildHeight() - 12) {
                    continue;
                }
                BlockState surface = level.getBlockState(new BlockPos(x, ground - 1, z));
                if (surface.is(Blocks.WATER) || surface.is(Blocks.LAVA)) {
                    continue;
                }
                return new BlockPos(x, ground, z);
            }
        }
        int fallback = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, baseX, baseZ);
        return new BlockPos(baseX, fallback, baseZ);
    }

    public static BlockPos findExisting(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 14;
        for (int dx = -LEGACY_RADIUS; dx <= LEGACY_RADIUS; dx += 2) {
            for (int dz = -LEGACY_RADIUS; dz <= LEGACY_RADIUS; dz += 2) {
                for (int y = top; y > top - 44; y--) {
                    if (y <= level.getMinBuildHeight()) {
                        break;
                    }
                    if (level.getBlockState(new BlockPos(x + dx, y, z + dz))
                            .is(Blocks.CHISELED_STONE_BRICKS)) {
                        return new BlockPos(x + dx, y, z + dz);
                    }
                }
            }
        }
        return null;
    }

    private static BlockPos adoptOrResolve(ServerLevel level, int index) {
        BlockPos legacy = findExisting(level, SITES[index][0], SITES[index][1]);
        return legacy != null ? legacy : resolveSite(level, SITES[index][0], SITES[index][1]);
    }

    private static boolean ensure(ServerLevel level, int index, SiteData sites) {
        BlockPos site = sites.get(KEYS[index]);
        if (built(level, site.getX(), site.getZ())) {
            return true;
        }
        if (!libraryReady()) {
            return false;
        }
        build(level, index, site.getX(), site.getY(), site.getZ());
        return true;
    }

    private static boolean libraryReady() {
        FragmentLibrary library = YmondfMod.services().find(FragmentLibrary.class).orElse(null);
        return library != null && library.contains(109) && library.contains(116);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (StoryProgressFlags.of(player).has(FLAG_STATIONS)) {
            return;
        }
        SiteData sites = SiteData.get(level);
        for (int index = 0; index < SITES.length; index++) {
            if (!sites.has(KEYS[index])) {
                continue;
            }
            BlockPos site = sites.get(KEYS[index]);
            double dx = player.getX() - site.getX();
            double dz = player.getZ() - site.getZ();
            if (dx * dx + dz * dz > NOTICE_RANGE * NOTICE_RANGE) {
                continue;
            }
            if (!areaLoaded(level, site.getX(), site.getZ(), HALF + 1) || !ensure(level, index, sites)) {
                continue;
            }
            StoryProgressFlags.of(player).set(FLAG_STATIONS, true);
            player.displayClientMessage(
                    Component.translatable("ymondf.prelude.station.found"), false);
            return;
        }
    }

    private static void build(ServerLevel level, int index, int x, int ground, int z) {
        SiteData.get(level).put(KEYS[index], new BlockPos(x, ground, z));
        int floorY = ground;
        int cellarTop = floorY - 1;
        int cellarBottom = floorY - CELLAR_DEPTH;
        int cellarFloor = cellarBottom - 1;
        RandomSource random = RandomSource.create(0x5DEECE66DL + index * 131L);

        for (int dx = -HALF - 1; dx <= HALF + 1; dx++) {
            for (int dz = -HALF - 1; dz <= HALF + 1; dz++) {
                for (int y = floorY - 1; y >= floorY - 3; y--) {
                    BlockPos pos = new BlockPos(x + dx, y, z + dz);
                    if (level.getBlockState(pos).is(Blocks.WATER)) {
                        level.setBlock(pos, Blocks.STONE_BRICKS.defaultBlockState(), 3);
                    }
                }
                BlockPos surface = new BlockPos(x + dx, floorY - 4, z + dz);
                if (level.getBlockState(surface).is(Blocks.WATER)) {
                    level.setBlock(surface, Blocks.STONE_BRICKS.defaultBlockState(), 3);
                }
            }
        }

        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                for (int y = floorY; y <= floorY + 9; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z + dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        int[][] surface = new int[2 * HALF + 1][2 * HALF + 1];
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                surface[dx + HALF][dz + HALF] = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
            }
        }

        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                boolean inside = Math.abs(dx) <= CELLAR_HALF && Math.abs(dz) <= CELLAR_HALF;
                for (int y = cellarBottom; y <= cellarTop; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z + dz),
                            inside ? Blocks.AIR.defaultBlockState() : rock(random), 3);
                }
                if (dx != 0 || dz != 0) {
                    level.setBlock(new BlockPos(x + dx, cellarFloor, z + dz),
                            Blocks.STONE_BRICKS.defaultBlockState(), 3);
                }
                int natural = surface[dx + HALF][dz + HALF];
                for (int y = cellarFloor - 1; y >= natural && y > cellarFloor - 9; y--) {
                    BlockPos pos = new BlockPos(x + dx, y, z + dz);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
                    }
                }
            }
        }

        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                level.setBlock(new BlockPos(x + dx, floorY, z + dz),
                        Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            }
        }

        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                if (Math.abs(dx) != HALF && Math.abs(dz) != HALF) {
                    continue;
                }
                boolean corner = Math.abs(dx) == HALF && Math.abs(dz) == HALF;
                boolean door = dz == -HALF && dx == 0;
                boolean window = (Math.abs(dx) == HALF && Math.abs(dz) == 1)
                        || (Math.abs(dz) == HALF && Math.abs(dx) == 1);
                for (int y = floorY + 1; y <= floorY + 4; y++) {
                    if (door && y <= floorY + 2) {
                        continue;
                    }
                    if (window && y == floorY + 2) {
                        level.setBlock(new BlockPos(x + dx, y, z + dz),
                                Blocks.GLASS_PANE.defaultBlockState(), 3);
                        continue;
                    }
                    level.setBlock(new BlockPos(x + dx, y, z + dz),
                            corner ? Blocks.SPRUCE_LOG.defaultBlockState()
                                    : Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
                }
            }
        }

        level.setBlock(new BlockPos(x, floorY + 1, z - HALF),
                Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        level.setBlock(new BlockPos(x, floorY + 2, z - HALF),
                Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);

        int[] roofHalf = {HALF, HALF - 1, HALF - 2};
        for (int step = 0; step < roofHalf.length; step++) {
            int half = roofHalf[step];
            int y = floorY + 5 + step;
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
                    level.setBlock(new BlockPos(x + dx, y, z + dz),
                            edge ? Blocks.SPRUCE_STAIRS.defaultBlockState()
                                    : Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
                }
            }
        }

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean edge = Math.abs(dx) == 1 || Math.abs(dz) == 1;
                level.setBlock(new BlockPos(x + dx, floorY + 9, z + dz),
                        edge ? Blocks.OAK_FENCE.defaultBlockState()
                                : Blocks.AIR.defaultBlockState(), 3);
            }
        }
        level.setBlock(new BlockPos(x, floorY + 9, z), Blocks.LANTERN.defaultBlockState(), 3);
        level.setBlock(new BlockPos(x + 2, floorY + 3, z - HALF),
                Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING,
                        Direction.NORTH), 3);

        for (int y = cellarBottom; y <= floorY; y++) {
            level.setBlock(new BlockPos(x + 2, y, z - 2),
                    Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST), 3);
        }
        level.setBlock(new BlockPos(x, cellarBottom, z), Blocks.LANTERN.defaultBlockState(), 3);

        BlockPos firstChest = new BlockPos(x - 2, cellarBottom, z + 1);
        BlockPos secondChest = new BlockPos(x - 2, cellarBottom, z + 2);
        level.setBlock(firstChest, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(secondChest, Blocks.CHEST.defaultBlockState(), 3);
        fillChests(level, index, firstChest, secondChest);

        BlockPos lectern = new BlockPos(x + 2, cellarBottom, z + 2);
        level.setBlock(lectern,
                Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.HAS_BOOK, Boolean.TRUE), 3);
        if (level.getBlockEntity(lectern) instanceof LecternBlockEntity blockEntity) {
            blockEntity.setBook(logBook(index));
        }

        lightCellar(level, x, z, cellarBottom, floorY);

        level.setBlock(new BlockPos(x, cellarFloor, z),
                Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), 3);
    }

    private static void fillChests(ServerLevel level, int index, BlockPos firstChest,
                                   BlockPos secondChest) {
        FragmentLibrary library = YmondfMod.services().get(FragmentLibrary.class);
        if (level.getBlockEntity(firstChest) instanceof ChestBlockEntity chest) {
            if (!chest.isEmpty()) {
                return;
            }
            int slot = 0;
            for (int number : PAGES[index]) {
                FragmentArticle article = library.byNumber(number).orElse(null);
                if (article != null) {
                    chest.setItem(slot++, fragmentStack(article));
                }
            }
            chest.setItem(slot, enchantedBook(level, index));
            int sealedSlot = 20;
            int texture = 51;
            for (String seal : SEALED[index]) {
                ItemStack page = new ItemStack(ModItems.FRAGMENT.get());
                page.set(ModDataComponents.SEALED_FRAGMENT.get(), seal);
                page.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(texture++));
                chest.setItem(sealedSlot++, page);
            }
        }
        if (level.getBlockEntity(secondChest) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(ModItems.MOON_SHARD.get(), SHARDS[index]));
        }
    }

    private static ItemStack fragmentStack(FragmentArticle article) {
        ItemStack stack = new ItemStack(ModItems.FRAGMENT.get());
        stack.set(ModDataComponents.FRAGMENT_NUMBER.get(), article.number());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(article.texture()));
        return stack;
    }

    private static ItemStack enchantedBook(ServerLevel level, int index) {
        ResourceKey<Enchantment> key = switch (index) {
            case 0 -> Enchantments.MENDING;
            case 1 -> Enchantments.PROTECTION;
            default -> Enchantments.UNBREAKING;
        };
        int power = index == 0 ? 1 : (index == 1 ? 3 : 2);
        Holder<Enchantment> enchantment = level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(enchantment, power);
        return book;
    }

    private static ItemStack logBook(int index) {
        String[] log = LOGS[Math.min(index, LOGS.length - 1)];
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        Filterable<Component> page = Filterable.passThrough(Component.translatable(log[1]));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough(LOG_TITLES[Math.min(index, LOG_TITLES.length - 1)]),
                "", 0, List.of(page), true));
        return book;
    }

    private static void lightCellar(ServerLevel level, int x, int z, int bottom, int top) {
        int[][] spots = {{0, 0}, {-2, -2}, {2, -2}, {-2, 2}, {2, 2}};
        for (int[] spot : spots) {
            BlockPos pos = new BlockPos(x + spot[0], top - 1, z + spot[1]);
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.LANTERN.defaultBlockState(), 3);
            }
        }
        BlockPos floorLamp = new BlockPos(x, bottom, z + 2);
        if (level.getBlockState(floorLamp).isAir()) {
            level.setBlock(floorLamp, Blocks.GLOWSTONE.defaultBlockState(), 3);
        }
    }

    private static BlockState rock(RandomSource random) {
        return random.nextFloat() < 0.35F
                ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                : Blocks.COBBLESTONE.defaultBlockState();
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

    private static boolean built(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int y = top + 6; y > top - 24; y--) {
                    if (y <= level.getMinBuildHeight()) {
                        break;
                    }
                    if (level.getBlockState(new BlockPos(x + dx, y, z + dz))
                            .is(Blocks.CHISELED_STONE_BRICKS)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private StationBuilder() {
    }
}
