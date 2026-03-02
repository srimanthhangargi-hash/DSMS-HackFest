package com.engati.dsms.migration.adapter;

import com.engati.dsms.migration.engine.MigrationAdapter;
import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.model.MigrationOperation;
import com.engati.dsms.migration.model.OperationType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class SqlLikeMigrationAdapter implements MigrationAdapter {

    @Override
    public boolean supports(DatabaseKind databaseKind) {
        return databaseKind == DatabaseKind.MARIADB
                || databaseKind == DatabaseKind.MYSQL
                || databaseKind == DatabaseKind.POSTGRESQL
                || databaseKind == DatabaseKind.ORACLE
                || databaseKind == DatabaseKind.SQLSERVER
                || databaseKind == DatabaseKind.SQLITE;
    }

    @Override
    public List<String> toNativeStatements(MigrationOperation operation) {
        return switch (operation.type()) {
            case CREATE_TABLE -> List.of(buildCreateTable(operation));
            case ADD_COLUMN -> List.of(buildAddColumn(operation));
            case DROP_COLUMN -> List.of(buildDropColumn(operation));
            case RAW_STATEMENT -> List.of(String.valueOf(operation.attributes().getOrDefault("statement", "")));
            default -> throw unsupported(operation.type());
        };
    }

    @SuppressWarnings("unchecked")
    private String buildCreateTable(MigrationOperation operation) {
        Object columnsObj = operation.attributes().get("columns");
        if (!(columnsObj instanceof List<?> columns) || columns.isEmpty()) {
            throw new IllegalArgumentException("CREATE_TABLE requires non-empty 'columns' list");
        }

        List<String> normalized = new ArrayList<>();
        for (Object column : columns) {
            normalized.add(String.valueOf(column));
        }

        return "CREATE TABLE " + operation.target() + " (" + String.join(", ", normalized) + ");";
    }

    private String buildAddColumn(MigrationOperation operation) {
        String column = String.valueOf(operation.attributes().getOrDefault("column", ""));
        if (column.isBlank()) {
            throw new IllegalArgumentException("ADD_COLUMN requires 'column' attribute");
        }
        return "ALTER TABLE " + operation.target() + " ADD COLUMN " + column + ";";
    }

    private String buildDropColumn(MigrationOperation operation) {
        String columnName = String.valueOf(operation.attributes().getOrDefault("columnName", ""));
        if (columnName.isBlank()) {
            throw new IllegalArgumentException("DROP_COLUMN requires 'columnName' attribute");
        }
        return "ALTER TABLE " + operation.target() + " DROP COLUMN " + columnName + ";";
    }

    private RuntimeException unsupported(OperationType type) {
        return new IllegalArgumentException("Unsupported SQL-like operation: " + type);
    }
}
