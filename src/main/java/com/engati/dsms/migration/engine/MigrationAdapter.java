package com.engati.dsms.migration.engine;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.model.MigrationOperation;

import java.util.List;

public interface MigrationAdapter {
    boolean supports(DatabaseKind databaseKind);

    List<String> toNativeStatements(MigrationOperation operation);
}
