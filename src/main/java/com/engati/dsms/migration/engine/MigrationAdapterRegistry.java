package com.engati.dsms.migration.engine;

import com.engati.dsms.migration.model.DatabaseKind;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MigrationAdapterRegistry {

    private final List<MigrationAdapter> adapters;

    public MigrationAdapterRegistry(List<MigrationAdapter> adapters) {
        this.adapters = List.copyOf(adapters);
    }

    public MigrationAdapter forKind(DatabaseKind databaseKind) {
        return adapters.stream()
                .filter(adapter -> adapter.supports(databaseKind))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No adapter for database kind: " + databaseKind));
    }
}
