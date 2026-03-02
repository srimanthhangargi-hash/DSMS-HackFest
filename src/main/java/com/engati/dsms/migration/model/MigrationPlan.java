package com.engati.dsms.migration.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record MigrationPlan(
        @NotBlank String id,
        @NotBlank String description,
        @NotEmpty List<@Valid MigrationChangeSet> changeSets
) {
    public MigrationPlan {
        changeSets = changeSets == null ? List.of() : List.copyOf(changeSets);
    }
}
