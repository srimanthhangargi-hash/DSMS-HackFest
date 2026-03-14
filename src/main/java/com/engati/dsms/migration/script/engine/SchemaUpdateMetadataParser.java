package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.script.model.SchemaUpdateMetadata;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SchemaUpdateMetadataParser {

    private SchemaUpdateMetadataParser() {
    }

    public static SchemaUpdateMetadata parseRequired(Path path) {
        Map<String, String> fields = new HashMap<>();
        List<String> lines;

        try {
            lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read migration script for metadata: " + path, ex);
        }

        for (String raw : lines) {
            String line = raw.trim();
            String commentBody = stripCommentPrefix(line);
            if (commentBody == null) {
                continue;
            }

            String trimmed = commentBody.trim();
            if (!trimmed.startsWith("@")) {
                continue;
            }

            int colon = trimmed.indexOf(':');
            if (colon <= 1 || colon == trimmed.length() - 1) {
                continue;
            }

            String key = trimmed.substring(1, colon).trim().toLowerCase();
            String value = trimmed.substring(colon + 1).trim();
            if (!value.isBlank()) {
                fields.putIfAbsent(key, value);
            }
        }

        String user = fields.get("user");
        String intent = fields.get("intent");

        if (isBlank(user) || isBlank(intent)) {
            throw new IllegalStateException(
                    "Missing required metadata in script " + path
                            + ". Required headers: @user and @intent in comment lines."
            );
        }

        return new SchemaUpdateMetadata(user, intent, fields.get("ticket"), fields.get("comment"));
    }

    private static String stripCommentPrefix(String line) {
        if (line.startsWith("--")) {
            return line.substring(2);
        }
        if (line.startsWith("//")) {
            return line.substring(2);
        }
        if (line.startsWith("#")) {
            return line.substring(1);
        }
        return null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
