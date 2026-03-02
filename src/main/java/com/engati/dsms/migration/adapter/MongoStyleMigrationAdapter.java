package com.engati.dsms.migration.adapter;

import com.engati.dsms.migration.engine.MigrationAdapter;
import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.model.MigrationOperation;
import com.engati.dsms.migration.model.OperationType;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MongoStyleMigrationAdapter implements MigrationAdapter {

    @Override
    public boolean supports(DatabaseKind databaseKind) {
        return databaseKind == DatabaseKind.MONGODB;
    }

    @Override
    public List<String> toNativeStatements(MigrationOperation operation) {
        return switch (operation.type()) {
            case CREATE_COLLECTION -> List.of("db.createCollection('" + operation.target() + "')");
            case CREATE_INDEX -> List.of(buildCreateIndex(operation));
            case RAW_STATEMENT -> List.of(String.valueOf(operation.attributes().getOrDefault("statement", "")));
            default -> throw unsupported(operation.type());
        };
    }

    private String buildCreateIndex(MigrationOperation operation) {
        String indexDoc = String.valueOf(operation.attributes().getOrDefault("index", "{}"));
        return "db." + operation.target() + ".createIndex(" + indexDoc + ")";
    }

    private RuntimeException unsupported(OperationType type) {
        return new IllegalArgumentException("Unsupported MongoDB operation: " + type);
    }
}
