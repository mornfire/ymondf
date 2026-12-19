package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.core.ModId;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class ArenaMutationData extends SavedData {
    private static final String DATA_NAME = "ymondf_arena_mutations";
    private static final String DIMENSIONS = "dimensions";
    private static final String BLOCKS = "blocks";
    private static final String WALLS = "walls";
    private static final String POS = "pos";
    private static final String STATE = "state";

    private final Map<ResourceLocation, Map<BlockPos, BlockState>> originals = new HashMap<>();

    private final Map<ResourceLocation, Set<BlockPos>> walls = new HashMap<>();

    public static ArenaMutationData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ArenaMutationData::new, ArenaMutationData::load,
                        DataFixTypes.LEVEL),
                DATA_NAME);
    }

    private static ArenaMutationData load(CompoundTag tag, HolderLookup.Provider registries) {
        ArenaMutationData data = new ArenaMutationData();
        HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        CompoundTag dimensions = tag.getCompound(DIMENSIONS);
        for (String dimension : dimensions.getAllKeys()) {
            ResourceLocation key = ResourceLocation.tryParse(dimension);
            if (key == null) {
                continue;
            }
            CompoundTag entry = dimensions.getCompound(dimension);

            ListTag blockList = entry.getList(BLOCKS, Tag.TAG_COMPOUND);
            Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
            for (int index = 0; index < blockList.size(); index++) {
                CompoundTag blockTag = blockList.getCompound(index);
                saved.put(BlockPos.of(blockTag.getLong(POS)),
                        NbtUtils.readBlockState(blocks, blockTag.getCompound(STATE)));
            }
            if (!saved.isEmpty()) {
                data.originals.put(key, saved);
            }

            ListTag wallList = entry.getList(WALLS, Tag.TAG_LONG);
            Set<BlockPos> wallPositions = new LinkedHashSet<>();
            for (int index = 0; index < wallList.size(); index++) {
                wallPositions.add(BlockPos.of(((LongTag) wallList.get(index)).getAsLong()));
            }
            if (!wallPositions.isEmpty()) {
                data.walls.put(key, wallPositions);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag dimensions = new CompoundTag();
        Set<ResourceLocation> keys = new LinkedHashSet<>();
        keys.addAll(originals.keySet());
        keys.addAll(walls.keySet());
        for (ResourceLocation dimension : keys) {
            CompoundTag entry = new CompoundTag();

            Map<BlockPos, BlockState> saved = originals.get(dimension);
            ListTag blockList = new ListTag();
            if (saved != null) {
                for (Map.Entry<BlockPos, BlockState> block : saved.entrySet()) {
                    CompoundTag blockTag = new CompoundTag();
                    blockTag.putLong(POS, block.getKey().asLong());
                    blockTag.put(STATE, NbtUtils.writeBlockState(block.getValue()));
                    blockList.add(blockTag);
                }
            }
            entry.put(BLOCKS, blockList);

            Set<BlockPos> wallPositions = walls.get(dimension);
            ListTag wallList = new ListTag();
            if (wallPositions != null) {
                for (BlockPos pos : wallPositions) {
                    wallList.add(LongTag.valueOf(pos.asLong()));
                }
            }
            entry.put(WALLS, wallList);
            dimensions.put(dimension.toString(), entry);
        }
        tag.put(DIMENSIONS, dimensions);
        return tag;
    }

    public static void remember(ServerLevel level, BlockPos pos, BlockState original) {
        if (level == null || pos == null || original == null) {
            return;
        }
        get(level).remember(level.dimension().location(), pos.immutable(), original);
    }

    public static void rememberWall(ServerLevel level, BlockPos pos, BlockState original) {
        if (level == null || pos == null || original == null) {
            return;
        }
        get(level).rememberWall(level.dimension().location(), pos.immutable(), original);
    }

    public static void clearWalls(ServerLevel level) {
        if (level == null) {
            return;
        }
        get(level).clearWalls(level, level.dimension().location());
    }

    public static void restoreAll(ServerLevel level) {
        if (level == null) {
            return;
        }
        get(level).restore(level, level.dimension().location());
    }

    public static void restoreAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            restoreAll(level);
        }
    }

    private synchronized void remember(ResourceLocation dimension, BlockPos pos, BlockState original) {
        Map<BlockPos, BlockState> saved = originals.computeIfAbsent(dimension,
                key -> new LinkedHashMap<>());
        if (saved.putIfAbsent(pos, original) == null) {
            setDirty();
        }
    }

    private synchronized void rememberWall(ResourceLocation dimension, BlockPos pos,
                                           BlockState original) {
        remember(dimension, pos, original);
        walls.computeIfAbsent(dimension, key -> new LinkedHashSet<>()).add(pos);
        setDirty();
    }

    private synchronized void clearWalls(ServerLevel level, ResourceLocation dimension) {
        Set<BlockPos> positions = walls.remove(dimension);
        if (positions == null || positions.isEmpty()) {
            return;
        }
        Map<BlockPos, BlockState> saved = originals.get(dimension);
        for (BlockPos pos : positions) {
            if (level.getBlockState(pos).is(Blocks.BLACK_WOOL)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            if (saved != null) {
                saved.remove(pos);
            }
        }
        if (saved != null && saved.isEmpty()) {
            originals.remove(dimension);
        }
        setDirty();
    }

    public static boolean isTemporaryState(BlockState state) {
        return state.isAir()
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.BLACK_WOOL)
                || state.is(Blocks.TINTED_GLASS)
                || state.is(Blocks.BARRIER);
    }

    private synchronized void restore(ServerLevel level, ResourceLocation dimension) {
        Map<BlockPos, BlockState> saved = originals.get(dimension);
        walls.remove(dimension);
        if (saved == null || saved.isEmpty()) {
            originals.remove(dimension);
            return;
        }
        Iterator<Map.Entry<BlockPos, BlockState>> iterator = saved.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, BlockState> entry = iterator.next();
            if (!isTemporaryState(level.getBlockState(entry.getKey()))) {
                continue;
            }
            level.setBlock(entry.getKey(), entry.getValue(), 2);
            iterator.remove();
        }
        if (saved.isEmpty()) {
            originals.remove(dimension);
        }
        setDirty();
    }

    public static void forget(ServerLevel level, Map<BlockPos, BlockState> written) {
        if (level == null || written == null || written.isEmpty()) {
            return;
        }
        get(level).forget(level.dimension().location(), written);
    }

    private synchronized void forget(ResourceLocation dimension, Map<BlockPos, BlockState> written) {
        Map<BlockPos, BlockState> saved = originals.get(dimension);
        if (saved == null) {
            return;
        }
        boolean changed = false;
        for (Map.Entry<BlockPos, BlockState> entry : written.entrySet()) {
            if (entry.getValue().equals(saved.get(entry.getKey()))) {
                saved.remove(entry.getKey());
                changed = true;
            }
        }
        if (saved.isEmpty()) {
            originals.remove(dimension);
        }
        if (changed) {
            setDirty();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        restoreAll(event.getServer());
    }

    private ArenaMutationData() {
    }
}
