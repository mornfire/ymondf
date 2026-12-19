package com.mornfire.ymondf.mc.content;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class IndexFiles {
    private static final Map<String, List<String>> KNOWN = Map.of(
            "story_chain", List.of("main", "prelude", "interlude"),
            "story_quest", List.of("moon_to_windless"),
            "fragment", List.of("fragments"),
            "story_dialogue", List.of("_index"),
            "story_cutscene", List.of("_index"),
            "world", List.of("mirror_regions"),
            "tapes", List.of("tapes"));

    static List<String> names(String directory) {
        return KNOWN.getOrDefault(directory, List.of());
    }

    private IndexFiles() {
    }
}
