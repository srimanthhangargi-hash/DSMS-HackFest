package com.engati.dsms.migration.script.model;

import java.nio.file.Path;

public record ScriptFile(
        String migrationId,
        String scriptId,
        Path path,
        String checksum,
        String extension,
        ScriptExecutionDirection direction,
        ScriptMetadata metadata
) {
}
