package com.engati.dsms.migration.script.config;

import com.engati.dsms.migration.model.ServiceType;

import java.util.EnumMap;
import java.util.Map;

public enum SchemaUpdateChangeLogCollection {
    MARIADB(ServiceType.MARIADB, "dsms_script_changelog_mariadb"),
    CLICKHOUSE(ServiceType.CLICKHOUSE, "dsms_script_changelog_clickhouse"),
    MONGODB(ServiceType.MONGODB, "dsms_script_changelog_mongodb"),
    KAFKA(ServiceType.KAFKA, "dsms_script_changelog_kafka");

    private static final Map<ServiceType, SchemaUpdateChangeLogCollection> BY_KIND = new EnumMap<>(ServiceType.class);

    static {
        for (SchemaUpdateChangeLogCollection value : values()) {
            BY_KIND.put(value.serviceType, value);
        }
    }

    private final ServiceType serviceType;
    private final String collectionName;

    SchemaUpdateChangeLogCollection(ServiceType serviceType, String collectionName) {
        this.serviceType = serviceType;
        this.collectionName = collectionName;
    }

    public String collectionName() {
        return collectionName;
    }

    public static SchemaUpdateChangeLogCollection forDatabase(ServiceType kind) {
        SchemaUpdateChangeLogCollection backend = BY_KIND.get(kind);
        if (backend == null) {
            throw new IllegalStateException("No changelog collection mapping configured for database kind: " + kind);
        }
        return backend;
    }
}
