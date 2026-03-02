package com.engati.dsms.migration.model;

import java.time.Instant;
import java.util.List;

public record MigrationRunResult(
        Instant executedAt,
        String targetId,
        DatabaseKind databaseKind,
        boolean dryRun,
        List<ChangeSetResult> results
) {
}
