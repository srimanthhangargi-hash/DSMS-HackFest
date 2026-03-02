package com.engati.dsms.migration.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.ArrayList;
import java.util.List;

public record MigrationChangeSet(
        @NotBlank String id,
        @NotBlank String author,
        List<DatabaseKind> databases,
        @NotEmpty List<@Valid MigrationOperation> operations
) {
    public MigrationChangeSet {
        databases = databases == null ? List.of() : List.copyOf(databases);
        operations = operations == null ? List.of() : List.copyOf(operations);
    }

    public boolean appliesTo(DatabaseKind kind) {
        return databases.isEmpty() || databases.contains(kind);
    }
}
