package com.engati.dsms.migration.adapter;

import com.engati.dsms.migration.engine.MigrationAdapter;
import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.model.MigrationOperation;
import com.engati.dsms.migration.model.OperationType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class HBaseStyleMigrationAdapter implements MigrationAdapter {

    @Override
    public boolean supports(DatabaseKind databaseKind) {
        return databaseKind == DatabaseKind.HBASE;
    }

    @Override
    public List<String> toNativeStatements(MigrationOperation operation) {
        return switch (operation.type()) {
            case CREATE_NAMESPACE -> List.of("create_namespace '" + operation.target() + "'");
            case CREATE_HBASE_TABLE -> List.of(buildCreateTable(operation));
            case RAW_STATEMENT -> List.of(String.valueOf(operation.attributes().getOrDefault("statement", "")));
            default -> throw unsupported(operation.type());
        };
    }

    private String buildCreateTable(MigrationOperation operation) {
        Object familiesObj = operation.attributes().get("columnFamilies");
        if (!(familiesObj instanceof List<?> families) || families.isEmpty()) {
            throw new IllegalArgumentException("CREATE_HBASE_TABLE requires 'columnFamilies' list");
        }

        List<String> normalizedFamilies = new ArrayList<>();
        for (Object family : families) {
            normalizedFamilies.add("'" + String.valueOf(family) + "'");
        }

        return "create '" + operation.target() + "', " + String.join(", ", normalizedFamilies);
    }

    private RuntimeException unsupported(OperationType type) {
        return new IllegalArgumentException("Unsupported HBase operation: " + type);
    }
}
