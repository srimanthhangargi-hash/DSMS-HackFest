package com.engati.dsms.migration.script;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import com.engati.dsms.migration.script.engine.ScriptMigrationService;
import com.engati.dsms.migration.script.executor.ScriptExecutor;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;
import com.engati.dsms.migration.script.model.ScriptFile;
import com.engati.dsms.migration.script.model.ScriptMigrationReport;
import com.engati.dsms.migration.script.model.ScriptRollbackReport;
import com.engati.dsms.migration.script.store.ScriptChangeLogStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ScriptMigrationServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void appliesOnceAndSkipsOnNextRun() throws IOException {
        Path scriptsRoot = tempDir.resolve("migrations");
        Path mariadb = scriptsRoot.resolve("mariadb");
        Files.createDirectories(mariadb);
        Files.writeString(mariadb.resolve("V001__init.up.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: initialize table",
                "create table t(id int);"
        ));

        ScriptMigrationProperties properties = new ScriptMigrationProperties();
        properties.setScriptsRoot(scriptsRoot.toString());

        InMemoryChangeLogStore changeLogStore = new InMemoryChangeLogStore();
        AtomicInteger executions = new AtomicInteger(0);

        ScriptExecutor executor = new ScriptExecutor() {
            @Override
            public boolean supports(DatabaseKind kind, ScriptFile scriptFile) {
                return kind == DatabaseKind.MARIADB && "sql".equals(scriptFile.extension());
            }

            @Override
            public void execute(ScriptFile scriptFile) {
                executions.incrementAndGet();
            }
        };

        ScriptMigrationService service = new ScriptMigrationService(properties, changeLogStore, List.of(executor));

        ScriptMigrationReport first = service.runPendingMigrations("local", DatabaseKind.MARIADB);
        ScriptMigrationReport second = service.runPendingMigrations("local", DatabaseKind.MARIADB);

        assertThat(first.appliedCount()).isEqualTo(1);
        assertThat(first.skippedCount()).isEqualTo(0);
        assertThat(second.appliedCount()).isEqualTo(0);
        assertThat(second.skippedCount()).isEqualTo(1);
        assertThat(executions.get()).isEqualTo(1);
    }

    @Test
    void rollsBackLatestAppliedMigrationsInReverseOrder() throws IOException {
        Path scriptsRoot = tempDir.resolve("migrations");
        Path mariadb = scriptsRoot.resolve("mariadb");
        Files.createDirectories(mariadb);

        Files.writeString(mariadb.resolve("V001__init.up.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: create table a",
                "create table a(id int);"
        ));
        Files.writeString(mariadb.resolve("V001__init.down.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: drop table a",
                "drop table a;"
        ));
        Files.writeString(mariadb.resolve("V002__extra.up.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: add x column",
                "alter table a add column x int;"
        ));
        Files.writeString(mariadb.resolve("V002__extra.down.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: remove x column",
                "alter table a drop column x;"
        ));

        ScriptMigrationProperties properties = new ScriptMigrationProperties();
        properties.setScriptsRoot(scriptsRoot.toString());

        InMemoryChangeLogStore changeLogStore = new InMemoryChangeLogStore();
        List<String> executedScripts = new ArrayList<>();

        ScriptExecutor executor = new ScriptExecutor() {
            @Override
            public boolean supports(DatabaseKind kind, ScriptFile scriptFile) {
                return kind == DatabaseKind.MARIADB && "sql".equals(scriptFile.extension());
            }

            @Override
            public void execute(ScriptFile scriptFile) {
                executedScripts.add(scriptFile.scriptId());
            }
        };

        ScriptMigrationService service = new ScriptMigrationService(properties, changeLogStore, List.of(executor));

        service.runPendingMigrations("local", DatabaseKind.MARIADB);
        ScriptRollbackReport rollback = service.rollback("local", DatabaseKind.MARIADB, 1);

        assertThat(rollback.rolledBackCount()).isEqualTo(1);
        assertThat(rollback.rolledBackMigrations()).containsExactly("mariadb/V002__extra");
        assertThat(rollback.remainingAppliedCount()).isEqualTo(1);
        assertThat(executedScripts).contains("mariadb/V002__extra.down.sql");
    }

    private static class InMemoryChangeLogStore implements ScriptChangeLogStore {
        private final List<ScriptExecutionRecord> records = new ArrayList<>();

        @Override
        public boolean isUpApplied(String targetId, DatabaseKind kind, String migrationId, String checksum) {
            boolean applied = false;
            for (ScriptExecutionRecord record : listRecords(targetId, kind)) {
                if (!record.migrationId().equals(migrationId) || record.status() != ScriptExecutionStatus.SUCCESS) {
                    continue;
                }
                if (record.direction() == ScriptExecutionDirection.UP) {
                    if (!record.checksum().equals(checksum)) {
                        throw new IllegalStateException("Checksum mismatch for " + migrationId);
                    }
                    applied = true;
                }
                if (record.direction() == ScriptExecutionDirection.DOWN) {
                    applied = false;
                }
            }
            return applied;
        }

        @Override
        public void recordExecution(String targetId, DatabaseKind kind, String migrationId, String scriptId, String checksum,
                                    String scriptUser, String scriptIntent,
                                    ScriptExecutionDirection direction, ScriptExecutionStatus status) {
            records.add(new ScriptExecutionRecord(
                    targetId,
                    kind,
                    migrationId,
                    scriptId,
                    checksum,
                    scriptUser,
                    scriptIntent,
                    direction,
                    status,
                    java.time.Instant.now().toString()
            ));
        }

        @Override
        public List<ScriptExecutionRecord> listRecords(String targetId, DatabaseKind kind) {
            List<ScriptExecutionRecord> out = new ArrayList<>();
            for (ScriptExecutionRecord record : records) {
                if (record.targetId().equals(targetId) && record.databaseKind() == kind) {
                    out.add(record);
                }
            }
            return out;
        }
    }
}
