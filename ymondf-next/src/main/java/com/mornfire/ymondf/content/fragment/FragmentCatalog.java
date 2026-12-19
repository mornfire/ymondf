package com.mornfire.ymondf.content.fragment;

import com.google.gson.JsonParser;
import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FragmentCatalog {
    public static FragmentLibrary load(JsonSource source, String directory, LoadReport report) {
        Map<Integer, FragmentArticle> loaded = new LinkedHashMap<>();
        for (Map.Entry<String, String> file : source.read(directory).entrySet()) {
            var root = JsonParser.parseString(file.getValue()).getAsJsonObject();
            for (String key : root.keySet()) {
                int number;
                try {
                    number = Integer.parseInt(key);
                } catch (NumberFormatException error) {
                    report.error("残页编号不是数字：" + key);
                    continue;
                }
                var entry = root.getAsJsonObject(key);
                String series = entry.has("series") ? entry.get("series").getAsString() : "";
                String tier = entry.has("tier") ? entry.get("tier").getAsString() : "";
                int texture = entry.has("texture")
                        ? entry.get("texture").getAsInt()
                        : FragmentArticle.textureFor(number);
                if (texture < 1 || texture > FragmentArticle.TEXTURE_VARIANTS) {
                    report.warn("残页 " + number + " 的贴图序号越界，按编号兜底：" + texture);
                    texture = FragmentArticle.textureFor(number);
                }
                if (loaded.putIfAbsent(number, new FragmentArticle(number, series, tier, texture)) != null) {
                    report.error("残页编号重复：" + number);
                }
            }
        }
        FragmentLibrary library = new FragmentLibrary();
        library.replace(loaded);
        return library;
    }

    private FragmentCatalog() {
    }
}
