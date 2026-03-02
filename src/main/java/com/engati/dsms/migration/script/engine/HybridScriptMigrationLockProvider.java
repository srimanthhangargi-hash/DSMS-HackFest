package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.config.ScriptChangeLogBackend;
import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import org.bson.Document;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class HybridScriptMigrationLockProvider implements ScriptMigrationLockProvider {

    private static final String JDBC_TABLE = "dsms_script_migration_lock";
    private static final String MONGO_COLLECTION = "dsms_script_migration_lock";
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
    @Nullable
    private final JdbcTemplate jdbcTemplate;
    @Nullable
    private final org.springframework.data.mongodb.core.MongoTemplate mongoTemplate;
    private final ConcurrentMap<String, String> localLocks = new ConcurrentHashMap<>();
    private final String ownerId = ownerId();
    private volatile boolean jdbcSchemaReady;

    public HybridScriptMigrationLockProvider(
            ScriptMigrationProperties properties,
            @Nullable JdbcTemplate jdbcTemplate,
            @Nullable org.springframework.data.mongodb.core.MongoTemplate mongoTemplate
    ) {
        this.properties = properties;
        this.jdbcTemplate = jdbcTemplate;
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public boolean acquire(String targetId, DatabaseKind kind) {
        if (!properties.isLockEnabled()) {
            return true;
        }
        String lockKey = lockKey(targetId, kind);
        ScriptChangeLogBackend backend = properties.getChangelogBackend();

        if (backend == ScriptChangeLogBackend.FILE) {
            return acquireLocal(lockKey);
        }
        if (backend == ScriptChangeLogBackend.JDBC) {
            return jdbcTemplate != null && acquireJdbc(lockKey);
        }
        if (backend == ScriptChangeLogBackend.MONGODB) {
            return mongoTemplate != null && acquireMongo(lockKey);
        }

        if (kind == DatabaseKind.MONGODB && mongoTemplate != null) {
            return acquireMongo(lockKey);
        }
        if (JDBC_KINDS.contains(kind) && jdbcTemplate != null) {
            return acquireJdbc(lockKey);
        }
        return acquireLocal(lockKey);
    }

    @Override
    public void release(String targetId, DatabaseKind kind) {
        if (!properties.isLockEnabled()) {
            return;
        }
        String lockKey = lockKey(targetId, kind);
        ScriptChangeLogBackend backend = properties.getChangelogBackend();

        if (backend == ScriptChangeLogBackend.FILE) {
            releaseLocal(lockKey);
            return;
        }
        if (backend == ScriptChangeLogBackend.JDBC) {
            if (jdbcTemplate != null) {
                releaseJdbc(lockKey);
            }
            return;
        }
        if (backend == ScriptChangeLogBackend.MONGODB) {
            if (mongoTemplate != null) {
                releaseMongo(lockKey);
            }
            return;
        }

        if (kind == DatabaseKind.MONGODB && mongoTemplate != null) {
            releaseMongo(lockKey);
            return;
        }
        if (JDBC_KINDS.contains(kind) && jdbcTemplate != null) {
            releaseJdbc(lockKey);
            return;
        }
        releaseLocal(lockKey);
    }

    private boolean acquireLocal(String lockKey) {
        return localLocks.putIfAbsent(lockKey, ownerId) == null;
    }

    private void releaseLocal(String lockKey) {
        localLocks.remove(lockKey, ownerId);
    }

    private boolean acquireJdbc(String lockKey) {
        ensureJdbcSchemaIfNeeded();
        try {
            jdbcTemplate.update(
                    "INSERT INTO " + JDBC_TABLE + " (lock_key, owner_id, acquired_at) VALUES (?, ?, ?)",
                    lockKey,
                    ownerId,
                    Instant.now().toString()
            );
            return true;
        } catch (DataIntegrityViolationException ex) {
            return false;
        }
    }

    private void releaseJdbc(String lockKey) {
        ensureJdbcSchemaIfNeeded();
        jdbcTemplate.update("DELETE FROM " + JDBC_TABLE + " WHERE lock_key = ? AND owner_id = ?", lockKey, ownerId);
    }

    private boolean acquireMongo(String lockKey) {
        try {
            Document lockDoc = new Document("_id", lockKey)
                    .append("ownerId", ownerId)
                    .append("acquiredAt", Instant.now().toString());
            mongoTemplate.getCollection(MONGO_COLLECTION).insertOne(lockDoc);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private void releaseMongo(String lockKey) {
        mongoTemplate.getCollection(MONGO_COLLECTION)
                .deleteOne(new Document("_id", lockKey).append("ownerId", ownerId));
    }

    private void ensureJdbcSchema() {
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS " + JDBC_TABLE + " ("
                        + "lock_key VARCHAR(255) PRIMARY KEY,"
                        + "owner_id VARCHAR(255) NOT NULL,"
                        + "acquired_at VARCHAR(64) NOT NULL"
                        + ")"
        );
    }

    private void ensureJdbcSchemaIfNeeded() {
        if (jdbcTemplate == null || jdbcSchemaReady) {
            return;
        }
        synchronized (this) {
            if (jdbcSchemaReady) {
                return;
            }
            ensureJdbcSchema();
            jdbcSchemaReady = true;
        }
    }

    private String lockKey(String targetId, DatabaseKind kind) {
        return targetId + ":" + kind.name();
    }

    private String ownerId() {
        String host = "unknown-host";
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ignored) {
        }
        String jvm = ManagementFactory.getRuntimeMXBean().getName();
        return host + ":" + jvm;
    }
}
