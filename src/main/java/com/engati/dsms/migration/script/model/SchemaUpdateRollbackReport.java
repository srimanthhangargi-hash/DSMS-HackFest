package com.engati.dsms.migration.script.model;

import com.engati.dsms.migration.model.ServiceType;

import java.time.Instant;
import java.util.List;

public record SchemaUpdateRollbackReport(
        Instant executedAt,
        String targetId,
        ServiceType serviceType,
        int requestedSteps,
        int rolledBackCount,
        int remainingAppliedCount,
        List<String> rolledBackMigrations
) {
}
