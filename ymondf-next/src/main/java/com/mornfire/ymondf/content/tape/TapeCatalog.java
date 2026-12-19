package com.mornfire.ymondf.content.tape;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TapeCatalog {

    public record TapeLine(String id, String volume, String speaker, String text, String voice,
                           String fragment, Map<String, Float> seconds) {

        /** 该行在指定语言下的声音事件 id；没有该语配音时回退中文。 */
        public String voiceFor(String lang) {
            String code = seconds.containsKey(lang) ? lang : TapeLanguages.DEFAULT;
            return "ymondf:tape/" + code + "/" + id;
        }

        /** 该行在指定语言下的时长（秒）；没有该语配音时回退中文。 */
        public float secondsFor(String lang) {
            Float value = seconds.get(lang);
            if (value == null) {
                value = seconds.get(TapeLanguages.DEFAULT);
            }
            return value == null ? 0.0F : value;
        }
    }

    public record TapeVolume(String id, String title, List<TapeLine> lines) {
    }

    private final List<TapeVolume> volumes;
    private final Map<String, TapeLine> byId = new LinkedHashMap<>();

    private TapeCatalog(List<TapeVolume> volumes) {
        this.volumes = List.copyOf(volumes);
        for (TapeVolume volume : this.volumes) {
            for (TapeLine line : volume.lines()) {
                byId.put(line.id(), line);
            }
        }
    }

    public static TapeCatalog load(JsonSource source, String directory, LoadReport report) {
        List<TapeVolume> loaded = new ArrayList<>();
        for (Map.Entry<String, String> file : source.read(directory).entrySet()) {
            try {
                JsonObject root = JsonParser.parseString(file.getValue()).getAsJsonObject();
                if (!root.has("volumes")) {
                    report.warn("tape catalog has no volumes: " + file.getKey());
                    continue;
                }
                for (var element : root.getAsJsonArray("volumes")) {
                    JsonObject volume = element.getAsJsonObject();
                    String id = string(volume, "id");
                    if (id.isBlank()) {
                        report.error("tape volume without id in " + file.getKey());
                        continue;
                    }
                    List<TapeLine> lines = new ArrayList<>();
                    if (volume.has("lines")) {
                        for (var lineElement : volume.getAsJsonArray("lines")) {
                            JsonObject line = lineElement.getAsJsonObject();
                            String lineId = string(line, "id");
                            if (lineId.isBlank()) {
                                report.error("tape line without id in " + id);
                                continue;
                            }
                            Map<String, Float> seconds = new LinkedHashMap<>();
                            if (line.has("seconds")) {
                                var secondsElement = line.get("seconds");
                                if (secondsElement.isJsonObject()) {
                                    for (var entry : secondsElement.getAsJsonObject().entrySet()) {
                                        seconds.put(entry.getKey(), entry.getValue().getAsFloat());
                                    }
                                } else {
                                    seconds.put(TapeLanguages.DEFAULT, secondsElement.getAsFloat());
                                }
                            }
                            lines.add(new TapeLine(lineId, id, string(line, "speaker"),
                                    string(line, "text"), string(line, "voice"),
                                    string(line, "fragment"), seconds));
                        }
                    }
                    loaded.add(new TapeVolume(id, string(volume, "title"), lines));
                }
            } catch (Exception error) {
                report.error("tape catalog parse failed (" + file.getKey() + "): "
                        + error.getMessage());
            }
        }
        return new TapeCatalog(loaded);
    }

    private static String string(JsonObject object, String field) {
        return object.has(field) && !object.get(field).isJsonNull()
                ? object.get(field).getAsString() : "";
    }

    public List<TapeVolume> volumes() {
        return volumes;
    }

    public int lineCount() {
        return byId.size();
    }

    public TapeLine find(String lineId) {
        return byId.get(lineId);
    }

    public TapeLine findFragmentLine(int fragment) {
        for (TapeLine line : byId.values()) {
            if (!line.fragment().isBlank() && line.fragment().equals(Integer.toString(fragment))) {
                return line;
            }
        }
        return null;
    }
}
