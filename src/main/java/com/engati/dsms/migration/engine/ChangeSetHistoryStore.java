package com.engati.dsms.migration.engine;

import com.engati.dsms.migration.model.MigrationTarget;

public interface ChangeSetHistoryStore {
    boolean wasApplied(MigrationTarget target, String changeSetId);

    void markApplied(MigrationTarget target, String changeSetId);
}
