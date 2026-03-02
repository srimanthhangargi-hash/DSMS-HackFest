package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

class JdbcScriptChangeLogStore implements ScriptChangeLogStore {

    private static final String TABLE = "dsms_script_changelog";
    private final JdbcTemplate jdbcTemplate;
    private volatile boolean schemaReady;

    JdbcScriptChangeLogStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean isUpApplied(String targetId, DatabaseKind kind, String migrationId, String checksum) {
        ensureSchemaIfNeeded();
        List<ScriptExecutionRecord> entries = listRecords(targetId, kind);
        boolean currentlyApplied = false;

        for (ScriptExecutionRecord entry : entries) {
            if (!entry.migrationId().equals(migrationId) || entry.status() != ScriptExecutionStatus.SUCCESS) {
                continue;
            }
            if (entry.direction() == ScriptExecutionDirection.UP) {
                if (!entry.checksum().equals(checksum)) {
                    throw new IllegalStateException("Script checksum changed after apply: " + migrationId
                            + ". Create a new migration file instead of editing old one.");
                }
                currentlyApplied = true;
            }
            if (entry.direction() == ScriptExecutionDirection.DOWN) {
                currentlyApplied = false;
            }
        }
        return currentlyApplied;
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
        ensureSchemaIfNeeded();
        String sql = "INSERT INTO " + TABLE + " (target_id, database_kind, migration_id, script_id, checksum, script_user, script_intent, direction, status, executed_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        jdbcTemplate.update(sql,
                targetId,
                kind.name(),
                migrationId,
                scriptId,
                checksum,
                scriptUser,
                scriptIntent,
                direction.name(),
                status.name(),
                Instant.now().toString()
        );
    }

    @Override
    public List<ScriptExecutionRecord> listRecords(String targetId, DatabaseKind kind) {
        ensureSchemaIfNeeded();
        String sql = "SELECT target_id, database_kind, migration_id, script_id, checksum, script_user, script_intent, direction, status, executed_at "
                + "FROM " + TABLE + " WHERE target_id = ? AND database_kind = ? ORDER BY id ASC";
        return jdbcTemplate.query(sql, this::toRecord, targetId, kind.name());
    }

    private ScriptExecutionRecord toRecord(ResultSet rs, int ignored) throws SQLException {
        return new ScriptExecutionRecord(
                rs.getString("target_id"),
                DatabaseKind.valueOf(rs.getString("database_kind")),
                rs.getString("migration_id"),
                rs.getString("script_id"),
                rs.getString("checksum"),
                rs.getString("script_user"),
                rs.getString("script_intent"),
                ScriptExecutionDirection.valueOf(rs.getString("direction")),
                ScriptExecutionStatus.valueOf(rs.getString("status")),
                rs.getString("executed_at")
        );
    }

    private void ensureSchema() {
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                        + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
                        + "target_id VARCHAR(255) NOT NULL,"
                        + "database_kind VARCHAR(64) NOT NULL,"
                        + "migration_id VARCHAR(1024) NOT NULL,"
                        + "script_id VARCHAR(1024) NOT NULL,"
                        + "checksum VARCHAR(128) NOT NULL,"
                        + "script_user VARCHAR(255),"
                        + "script_intent VARCHAR(2000),"
                        + "direction VARCHAR(16) NOT NULL,"
                        + "status VARCHAR(32) NOT NULL,"
                        + "executed_at VARCHAR(64) NOT NULL"
                        + ")"
        );
        try {
            jdbcTemplate.execute("CREATE INDEX idx_dsms_changelog_target_kind ON " + TABLE + " (target_id, database_kind)");
        } catch (RuntimeException ignored) {
            // Ignore if index already exists or dialect doesn't support the statement form.
        }
    }

    private void ensureSchemaIfNeeded() {
        if (schemaReady) {
            return;
        }
        synchronized (this) {
            if (schemaReady) {
                return;
            }
            ensureSchema();
            schemaReady = true;
        }
    }
}
