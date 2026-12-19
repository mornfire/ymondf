package com.mornfire.ymondf.mc.content;

import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.core.ModId;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ClasspathJsonSource implements JsonSource {
    @Override
    public Map<String, String> read(String directory) {
        Map<String, String> files = new LinkedHashMap<>();

        for (String name : IndexFiles.names(directory)) {
            String path = "data/" + ModId.MOD_ID + "/" + directory + "/" + name + ".json";
            try (InputStream input = ClasspathJsonSource.class.getClassLoader()
                    .getResourceAsStream(path)) {
                if (input == null) {
                    continue;
                }
                files.put(name, new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                        .lines().reduce("", (left, right) -> left + right + "\n"));
            } catch (Exception ignored) {

            }
        }
        return files;
    }
}
