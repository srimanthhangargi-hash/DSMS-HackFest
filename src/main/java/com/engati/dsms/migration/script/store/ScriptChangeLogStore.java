package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;

import java.util.List;

public interface ScriptChangeLogStore {

    boolean isUpApplied(String targetId, DatabaseKind kind, String migrationId, String checksum);

    void recordExecution(
            String targetId,
            DatabaseKind kind,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            ScriptExecutionDirection direction,
            ScriptExecutionStatus status
    );

    List<ScriptExecutionRecord> listRecords(String targetId, DatabaseKind kind);

    record ScriptExecutionRecord(
            String targetId,
            DatabaseKind databaseKind,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            ScriptExecutionDirection direction,
            ScriptExecutionStatus status,
            String executedAt
    ) {
    }
}
