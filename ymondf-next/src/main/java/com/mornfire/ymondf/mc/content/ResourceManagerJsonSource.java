package com.mornfire.ymondf.mc.content;

import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.core.ModId;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ResourceManagerJsonSource implements JsonSource {
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);

    private final ResourceManager manager;

    public ResourceManagerJsonSource(ResourceManager manager) {
        this.manager = manager;
    }

    @Override
    public Map<String, String> read(String directory) {
        Map<String, String> files = new LinkedHashMap<>();
        Map<ResourceLocation, Resource> found = manager.listResources(directory,
                location -> location.getPath().endsWith(".json"));
        List<String> foreign = new ArrayList<>();
        int foreignCount = 0;
        for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
            ResourceLocation location = entry.getKey();
            if (!ModId.MOD_ID.equals(location.getNamespace())) {
                foreignCount++;
                if (foreign.size() < 3) {
                    foreign.add(location.toString());
                }
                continue;
            }
            String path = location.getPath();
            String name = path.substring(path.lastIndexOf('/') + 1,
                    path.length() - ".json".length());
            if (name.startsWith("_")) {
                continue;
            }
            try (var input = entry.getValue().open();
                 var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String previous = files.put(name, reader.lines().reduce("", (left, right) -> left + right + "\n"));
                if (previous != null) {

                    LOG.warn("[ymondf] {} 下多条记录共用文件名 {}，{} 已覆盖", directory, name, location);
                }
            } catch (Exception ignored) {

            }
        }
        if (foreignCount > 0) {
            LOG.warn("[ymondf] {} 下有 {} 个非 ymondf 命名空间的 json 被跳过（{}）",
                    directory, foreignCount, String.join(", ", foreign));
        }
        return files;
    }

    public static String root() {
        return "data/" + ModId.MOD_ID + "/";
    }
}
