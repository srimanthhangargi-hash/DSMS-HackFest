package com.engati.dsms.migration.script.model;

public record ScriptMetadata(
        String user,
        String intent,
        String ticket,
        String comment
) {
}
