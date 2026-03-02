package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.model.DatabaseKind;

public interface ScriptMigrationLockProvider {

    boolean acquire(String targetId, DatabaseKind kind);

    void release(String targetId, DatabaseKind kind);
}
