package com.engati.dsms.migration.script.model;

import com.engati.dsms.migration.model.ServiceType;

import java.time.Instant;
import java.util.List;

public record SchemaUpdateReport(
        Instant executedAt,
        String targetId,
        ServiceType serviceType,
        int appliedCount,
        int skippedCount,
        List<String> appliedScripts,
        List<String> skippedScripts
) {
}
