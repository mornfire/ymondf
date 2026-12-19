package com.mornfire.ymondf.mc.world;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

public final class SiteData extends SavedData {
    private static final String DATA_NAME = "ymondf_prelude_sites";
    private static final String TAG_SITES = "sites";

    private static final Map<String, BlockPos> NOMINAL = Map.of(
            "station_a", new BlockPos(280, 0, -260),
            "station_b", new BlockPos(340, 0, 300),
            "station_c", new BlockPos(-320, 0, 120),
            "well", new BlockPos(420, 0, -380));

    private final Map<String, BlockPos> positions = new LinkedHashMap<>();

    public static SiteData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SiteData::new, SiteData::load, DataFixTypes.LEVEL),
                DATA_NAME);
    }

    private static SiteData load(CompoundTag tag, HolderLookup.Provider registries) {
        SiteData data = new SiteData();
        CompoundTag sites = tag.getCompound(TAG_SITES);
        for (String key : sites.getAllKeys()) {
            data.positions.put(key, BlockPos.of(sites.getLong(key)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag sites = new CompoundTag();
        positions.forEach((key, pos) -> sites.putLong(key, pos.asLong()));
        tag.put(TAG_SITES, sites);
        return tag;
    }

    public void put(String key, BlockPos pos) {
        BlockPos old = positions.put(key, pos);
        if (old == null || !old.equals(pos)) {
            setDirty();
        }
    }

    public BlockPos get(String key) {
        return positions.getOrDefault(key, NOMINAL.getOrDefault(key, BlockPos.ZERO));
    }

    public boolean has(String key) {
        return positions.containsKey(key);
    }
}
