package com.engati.dsms.migration.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MigrationRunRequest(
        @NotBlank String targetId,
        @NotNull DatabaseKind databaseKind,
        boolean dryRun
) {
}
