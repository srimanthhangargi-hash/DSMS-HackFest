package com.engati.dsms.migration.script.model;

public record SchemaUpdateMetadata(
        String user,
        String intent,
        String ticket,
        String comment
) {
}
