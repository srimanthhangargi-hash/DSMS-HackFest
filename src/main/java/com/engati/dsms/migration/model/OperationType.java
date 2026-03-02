package com.engati.dsms.migration.model;

public enum OperationType {
    CREATE_TABLE,
    ADD_COLUMN,
    DROP_COLUMN,
    CREATE_COLLECTION,
    CREATE_INDEX,
    CREATE_NAMESPACE,
    CREATE_HBASE_TABLE,
    RAW_STATEMENT
}
