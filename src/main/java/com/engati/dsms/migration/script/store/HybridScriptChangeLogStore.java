package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.config.ScriptChangeLogBackend;
import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Component
public class HybridScriptChangeLogStore implements ScriptChangeLogStore {

    private static final Set<DatabaseKind> JDBC_KINDS = EnumSet.of(
            DatabaseKind.MARIADB,
            DatabaseKind.MYSQL,
            DatabaseKind.POSTGRESQL,
            DatabaseKind.ORACLE,
            DatabaseKind.SQLSERVER,
            DatabaseKind.SQLITE,
            DatabaseKind.CLICKHOUSE
    );

    private final ScriptMigrationProperties properties;
    private final ScriptChangeLogStore fileStore;
    @Nullable
    private final ScriptChangeLogStore jdbcStore;
    @Nullable
    private final ScriptChangeLogStore mongoStore;

    public HybridScriptChangeLogStore(
            ScriptMigrationProperties properties,
            @Nullable JdbcTemplate jdbcTemplate,
            @Nullable org.springframework.data.mongodb.core.MongoTemplate mongoTemplate
    ) {
        this.properties = properties;
        this.fileStore = new FileScriptChangeLogStore(properties);
        this.jdbcStore = jdbcTemplate == null ? null : new JdbcScriptChangeLogStore(jdbcTemplate);
        this.mongoStore = mongoTemplate == null ? null : new MongoScriptChangeLogStore(mongoTemplate);
    }

    @Override
    public boolean isUpApplied(String targetId, DatabaseKind kind, String migrationId, String checksum) {
        return resolveStore(kind).isUpApplied(targetId, kind, migrationId, checksum);
    }

    @Override
    public void recordExecution(
            String targetId,
            DatabaseKind kind,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            ScriptExecutionDirection direction,
            ScriptExecutionStatus status
    ) {
        resolveStore(kind).recordExecution(
                targetId, kind, migrationId, scriptId, checksum, scriptUser, scriptIntent, direction, status
        );
    }

    @Override
    public List<ScriptExecutionRecord> listRecords(String targetId, DatabaseKind kind) {
        return resolveStore(kind).listRecords(targetId, kind);
    }

    private ScriptChangeLogStore resolveStore(DatabaseKind kind) {
        ScriptChangeLogBackend backend = properties.getChangelogBackend();

        if (backend == ScriptChangeLogBackend.FILE) {
            return fileStore;
        }
        if (backend == ScriptChangeLogBackend.JDBC) {
            return requireJdbcStore(kind);
        }
        if (backend == ScriptChangeLogBackend.MONGODB) {
            return requireMongoStore(kind);
        }

        if (kind == DatabaseKind.MONGODB && mongoStore != null) {
            return mongoStore;
        }
        if (JDBC_KINDS.contains(kind) && jdbcStore != null) {
            return jdbcStore;
        }
        return fileStore;
    }

    private ScriptChangeLogStore requireJdbcStore(DatabaseKind kind) {
        if (jdbcStore == null) {
            throw new IllegalStateException("JDBC changelog backend selected but JdbcTemplate is unavailable for " + kind);
        }
        return jdbcStore;
    }

    private ScriptChangeLogStore requireMongoStore(DatabaseKind kind) {
        if (mongoStore == null) {
            throw new IllegalStateException("MongoDB changelog backend selected but MongoTemplate is unavailable for " + kind);
        }
        return mongoStore;
    }
}
