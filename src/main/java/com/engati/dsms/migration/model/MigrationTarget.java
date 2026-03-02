package com.engati.dsms.migration.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MigrationTarget(
        @NotBlank String targetId,
        @NotNull DatabaseKind databaseKind
) {
}
