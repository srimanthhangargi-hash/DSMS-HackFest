package com.engati.dsms.migration.model;

import java.util.List;

public record ChangeSetResult(
        String planId,
        String changeSetId,
        ChangeSetStatus status,
        List<String> generatedStatements
) {
}
