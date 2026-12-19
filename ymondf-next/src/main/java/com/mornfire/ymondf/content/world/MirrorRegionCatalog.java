package com.mornfire.ymondf.content.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import com.mornfire.ymondf.core.ModId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 读取 {@code data/ymondf/world/*.json} 里的镜像化区域定义。
 *
 * <p>文件格式：
 * <pre>{@code
 * {
 *   "flag": "ymondf:world_mirrored",
 *   "palette": { "minecraft:stone": "minecraft:tuff" },
 *   "regions": [
 *     {
 *       "id": "station_a",
 *       "anchor": "station_a",
 *       "offset": [-12, -6, -12],
 *       "size": [25, 12, 25],
 *       "flip_x": true,
 *       "tier": "partial",
 *       "replace": { "minecraft:oak_planks": "minecraft:dark_oak_planks" }
 *     }
 *   ]
 * }
 * }</pre>
 */
public final class MirrorRegionCatalog {
    public static final String DEFAULT_FLAG = ModId.MOD_ID + ":world_mirrored";
    public static final String DIRECTORY = "world";

    private static final int MAX_AXIS = 64;
    private static final int MAX_VOLUME = 65536;

    private final String flag;
    private final Map<String, MirrorRegion> regions;

    private MirrorRegionCatalog(String flag, Map<String, MirrorRegion> regions) {
        this.flag = flag;
        this.regions = Map.copyOf(regions);
    }

    public static MirrorRegionCatalog load(JsonSource source, LoadReport report) {
        Map<String, MirrorRegion> regions = new LinkedHashMap<>();
        String flag = DEFAULT_FLAG;
        for (Map.Entry<String, String> entry : source.read(DIRECTORY).entrySet()) {
            String name = entry.getKey();
            JsonObject root;
            try {
                root = JsonParser.parseString(entry.getValue()).getAsJsonObject();
            } catch (RuntimeException error) {
                report.error("镜像区域文件 " + name + " 解析失败：" + error.getMessage());
                continue;
            }
            if (root.has("flag") && root.get("flag").isJsonPrimitive()) {
                flag = root.get("flag").getAsString();
            }
            Map<String, String> palette = readReplacements(root.getAsJsonObject("palette"));
            JsonArray array = root.getAsJsonArray("regions");
            if (array == null) {
                report.warn("镜像区域文件 " + name + " 没有 regions 数组");
                continue;
            }
            int index = 0;
            for (JsonElement element : array) {
                index++;
                if (!element.isJsonObject()) {
                    report.error("镜像区域 " + name + "#" + index + " 不是对象");
                    continue;
                }
                MirrorRegion region = readRegion(name, index, element.getAsJsonObject(), palette, report);
                if (region == null) {
                    continue;
                }
                if (regions.putIfAbsent(region.id(), region) != null) {
                    report.error("镜像区域 id 重复：" + region.id());
                }
            }
        }
        return new MirrorRegionCatalog(flag, regions);
    }

    private static MirrorRegion readRegion(String file, int index, JsonObject json,
                                           Map<String, String> palette, LoadReport report) {
        String id = json.has("id") ? json.get("id").getAsString() : file + "_" + index;
        String anchor = json.has("anchor") ? json.get("anchor").getAsString() : "";
        int[] offset = readInts(json.getAsJsonArray("offset"), 3);
        int[] size = readInts(json.getAsJsonArray("size"), 3);
        if (anchor.isEmpty()) {
            report.error("镜像区域 " + id + " 缺少 anchor");
            return null;
        }
        if (offset == null || size == null) {
            report.error("镜像区域 " + id + " 的 offset/size 必须是 3 个整数");
            return null;
        }
        for (int axis : size) {
            if (axis < 1 || axis > MAX_AXIS) {
                report.error("镜像区域 " + id + " 的尺寸必须在 1–" + MAX_AXIS + " 之间：" + axis);
                return null;
            }
        }
        long volume = (long) size[0] * size[1] * size[2];
        if (volume > MAX_VOLUME) {
            report.error("镜像区域 " + id + " 体积 " + volume + " 超过上限 " + MAX_VOLUME);
            return null;
        }
        Map<String, String> replace = new LinkedHashMap<>(palette);
        replace.putAll(readReplacements(json.getAsJsonObject("replace")));
        if (replace.isEmpty()) {
            report.warn("镜像区域 " + id + " 没有可替换的方块，应用时不会改变任何东西");
        }
        boolean flipX = json.has("flip_x") && json.get("flip_x").getAsBoolean();
        boolean fullTier = json.has("tier") && "full".equals(json.get("tier").getAsString());
        return new MirrorRegion(id, anchor,
                offset[0], offset[1], offset[2],
                size[0], size[1], size[2],
                flipX, fullTier, replace);
    }

    private static int[] readInts(JsonArray array, int expected) {
        if (array == null || array.size() != expected) {
            return null;
        }
        int[] values = new int[expected];
        for (int index = 0; index < expected; index++) {
            JsonElement element = array.get(index);
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
                return null;
            }
            values[index] = element.getAsInt();
        }
        return values;
    }

    private static Map<String, String> readReplacements(JsonObject json) {
        Map<String, String> replacements = new LinkedHashMap<>();
        if (json == null) {
            return replacements;
        }
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String to = entry.getValue().isJsonPrimitive()
                    ? entry.getValue().getAsString()
                    : parseBlockName(entry.getValue());
            if (to != null && !to.isBlank()) {
                replacements.put(entry.getKey(), to);
            }
        }
        return replacements;
    }

    private static String parseBlockName(JsonElement element) {
        if (element != null && element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("to") && object.get("to").isJsonPrimitive()) {
                return object.get("to").getAsString();
            }
        }
        return null;
    }

    public String flag() {
        return flag;
    }

    public Map<String, MirrorRegion> regions() {
        return regions;
    }
}
