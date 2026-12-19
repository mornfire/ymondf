package com.mornfire.ymondf.mc.world;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 镜像化区域的原方块快照。世界 flag 一改，方块在这里留底，撤销镜像时按快照还原。
 *
 * <p>与竞技场那种「临时状态」不同，镜像化是持久的世界变化：
 * 它不随服务器关闭还原，只有显式关闭 flag 或执行 {@code /ymondf mirror off} 才回滚。
 *
 * <p>快照里保存的是「写入之前那一格是什么」。还原时无条件写回原状态，
 * 因为区域是模组自己划定的；玩家后来在区域里搭的东西会一起被覆盖，
 * 这是「整块地镜像化」的语义，命令输出里会提示这一点。
 */
public final class MirrorData extends SavedData {
    private static final String DATA_NAME = "ymondf_mirror_regions";
    private static final String REGIONS = "regions";
    private static final String DIMENSION = "dimension";
    private static final String BLOCKS = "blocks";
    private static final String POS = "pos";
    private static final String STATE = "state";
    private static final String WRITTEN_AT = "writtenAt";

    public record Applied(ResourceLocation dimension, long writtenAt,
                          Map<BlockPos, BlockState> originals) {
    }

    private final Map<String, Applied> applied = new HashMap<>();

    public static MirrorData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(MirrorData::new, MirrorData::load, DataFixTypes.LEVEL),
                DATA_NAME);
    }

    private static MirrorData load(CompoundTag tag, HolderLookup.Provider registries) {
        MirrorData data = new MirrorData();
        HolderGetter<Block> blocks = registries.lookupOrThrow(Registries.BLOCK);
        CompoundTag regions = tag.getCompound(REGIONS);
        for (String regionId : regions.getAllKeys()) {
            CompoundTag entry = regions.getCompound(regionId);
            ResourceLocation dimension = ResourceLocation.tryParse(entry.getString(DIMENSION));
            if (dimension == null) {
                continue;
            }
            Map<BlockPos, BlockState> originals = new LinkedHashMap<>();
            ListTag blockList = entry.getList(BLOCKS, Tag.TAG_COMPOUND);
            for (int index = 0; index < blockList.size(); index++) {
                CompoundTag blockTag = blockList.getCompound(index);
                originals.put(BlockPos.of(blockTag.getLong(POS)),
                        NbtUtils.readBlockState(blocks, blockTag.getCompound(STATE)));
            }
            data.applied.put(regionId, new Applied(dimension, entry.getLong(WRITTEN_AT), originals));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag regions = new CompoundTag();
        for (Map.Entry<String, Applied> entry : applied.entrySet()) {
            CompoundTag region = new CompoundTag();
            Applied state = entry.getValue();
            region.putString(DIMENSION, state.dimension().toString());
            region.putLong(WRITTEN_AT, state.writtenAt());
            ListTag blockList = new ListTag();
            for (Map.Entry<BlockPos, BlockState> block : state.originals().entrySet()) {
                CompoundTag blockTag = new CompoundTag();
                blockTag.putLong(POS, block.getKey().asLong());
                blockTag.put(STATE, NbtUtils.writeBlockState(block.getValue()));
                blockList.add(blockTag);
            }
            region.put(BLOCKS, blockList);
            regions.put(entry.getKey(), region);
        }
        tag.put(REGIONS, regions);
        return tag;
    }

    public boolean isApplied(String regionId) {
        return applied.containsKey(regionId);
    }

    public Applied applied(String regionId) {
        return applied.get(regionId);
    }

    public void markApplied(String regionId, ResourceLocation dimension,
                            Map<BlockPos, BlockState> originals, long writtenAt) {
        applied.put(regionId, new Applied(dimension, writtenAt, new LinkedHashMap<>(originals)));
        setDirty();
    }

    public void clear(String regionId) {
        if (applied.remove(regionId) != null) {
            setDirty();
        }
    }

    public Map<String, Applied> all() {
        return Map.copyOf(applied);
    }

    /** 把某个区域里的方块按快照写回。返回还原的方块数。 */
    public int restore(ServerLevel level, String regionId) {
        Applied state = applied.get(regionId);
        if (state == null || !state.dimension().equals(level.dimension().location())) {
            return 0;
        }
        int restored = 0;
        for (Map.Entry<BlockPos, BlockState> entry : state.originals().entrySet()) {
            BlockPos pos = entry.getKey();
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            level.setBlock(pos, entry.getValue(), 2);
            restored++;
        }
        clear(regionId);
        return restored;
    }

    private MirrorData() {
    }
}
