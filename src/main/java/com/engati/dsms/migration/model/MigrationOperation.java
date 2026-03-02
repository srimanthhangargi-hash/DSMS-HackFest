package com.engati.dsms.migration.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;

public record MigrationOperation(
        @NotNull OperationType type,
        @NotBlank String target,
        Map<String, Object> attributes
) {
    public MigrationOperation {
        attributes = attributes == null ? new LinkedHashMap<>() : new LinkedHashMap<>(attributes);
    }
}
