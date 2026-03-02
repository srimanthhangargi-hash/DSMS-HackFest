package com.engati.dsms.migration.script.model;

import com.engati.dsms.migration.model.DatabaseKind;

import java.time.Instant;
import java.util.List;

public record ScriptRollbackReport(
        Instant executedAt,
        String targetId,
        DatabaseKind databaseKind,
        int requestedSteps,
        int rolledBackCount,
        int remainingAppliedCount,
        List<String> rolledBackMigrations
) {
}
