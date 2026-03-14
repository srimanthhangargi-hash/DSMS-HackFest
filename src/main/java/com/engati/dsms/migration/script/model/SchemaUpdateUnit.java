package com.engati.dsms.migration.script.model;

import java.nio.file.Path;

public record SchemaUpdateUnit(
        String migrationId,
        String scriptId,
        Path path,
        String checksum,
        String extension,
        SchemaUpdateDirection direction,
        SchemaUpdateMetadata metadata
) {
}
