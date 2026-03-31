package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.model.SchemaUpdateDirection;
import com.engati.dsms.migration.script.model.SchemaUpdateStatus;

import java.util.List;

public interface SchemaUpdateChangeLogStore {

    boolean isUpApplied(String targetId, ServiceType kind, String migrationId, String checksum);

    void recordExecution(
            String targetId,
            ServiceType kind,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            SchemaUpdateDirection direction,
            SchemaUpdateStatus status
    );

    List<ScriptExecutionRecord> listRecords(String targetId, ServiceType kind);

    record ScriptExecutionRecord(
            String targetId,
            ServiceType serviceType,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            SchemaUpdateDirection direction,
            SchemaUpdateStatus status,
            String executedAt
    ) {
    }
}
