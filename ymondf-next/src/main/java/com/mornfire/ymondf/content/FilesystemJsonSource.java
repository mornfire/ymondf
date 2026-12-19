package com.mornfire.ymondf.content;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FilesystemJsonSource implements JsonSource {
    private final Path dataRoot;

    public FilesystemJsonSource(Path dataRoot) {
        this.dataRoot = dataRoot;
    }

    @Override
    public Map<String, String> read(String directory) {
        Map<String, String> files = new LinkedHashMap<>();
        Path dir = dataRoot.resolve(directory);
        if (!Files.isDirectory(dir)) {
            return files;
        }
        try (var stream = Files.list(dir)) {
            for (Path file : stream.filter(path -> path.toString().endsWith(".json"))
                    .sorted().toList()) {
                String name = file.getFileName().toString();
                files.put(name.substring(0, name.length() - ".json".length()),
                        Files.readString(file, StandardCharsets.UTF_8));
            }
        } catch (IOException error) {
            throw new UncheckedIOException("读目录失败: " + dir, error);
        }
        return files;
    }

    private static final class UncheckedIOException extends RuntimeException {
        UncheckedIOException(String message, IOException cause) {
            super(message, cause);
        }
    }
}
