package com.engati.dsms.migration.script.model;

import com.engati.dsms.migration.model.DatabaseKind;

import java.time.Instant;
import java.util.List;

public record ScriptMigrationReport(
        Instant executedAt,
        String targetId,
        DatabaseKind databaseKind,
        int appliedCount,
        int skippedCount,
        List<String> appliedScripts,
        List<String> skippedScripts
) {
}
