package com.engati.dsms.migration.script;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import com.engati.dsms.migration.script.engine.SchemaUpdateService;
import com.engati.dsms.migration.script.executor.SchemaUpdateExecutor;
import com.engati.dsms.migration.script.model.SchemaUpdateDirection;
import com.engati.dsms.migration.script.model.SchemaUpdateStatus;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;
import com.engati.dsms.migration.script.model.SchemaUpdateReport;
import com.engati.dsms.migration.script.model.SchemaUpdateRollbackReport;
import com.engati.dsms.migration.script.store.SchemaUpdateChangeLogStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaUpdateServiceTest {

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

        SchemaUpdateProperties properties = new SchemaUpdateProperties();
        properties.setScriptsRoot(scriptsRoot.toString());

        InMemoryChangeLogStore changeLogStore = new InMemoryChangeLogStore();
        AtomicInteger executions = new AtomicInteger(0);

        SchemaUpdateExecutor executor = new SchemaUpdateExecutor() {
            @Override
            public Set<ServiceType> supportedServiceTypes() {
                return Set.of(ServiceType.MARIADB);
            }

            @Override
            public boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile) {
                return kind == ServiceType.MARIADB && "sql".equals(scriptFile.extension());
            }

            @Override
            public void execute(SchemaUpdateUnit scriptFile) {
                executions.incrementAndGet();
            }
        };

        SchemaUpdateService service = new SchemaUpdateService(properties, changeLogStore, List.of(executor));

        SchemaUpdateReport first = service.runPendingMigrations("local", ServiceType.MARIADB);
        SchemaUpdateReport second = service.runPendingMigrations("local", ServiceType.MARIADB);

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

        SchemaUpdateProperties properties = new SchemaUpdateProperties();
        properties.setScriptsRoot(scriptsRoot.toString());

        InMemoryChangeLogStore changeLogStore = new InMemoryChangeLogStore();
        List<String> executedScripts = new ArrayList<>();

        SchemaUpdateExecutor executor = new SchemaUpdateExecutor() {
            @Override
            public Set<ServiceType> supportedServiceTypes() {
                return Set.of(ServiceType.MARIADB);
            }

            @Override
            public boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile) {
                return kind == ServiceType.MARIADB && "sql".equals(scriptFile.extension());
            }

            @Override
            public void execute(SchemaUpdateUnit scriptFile) {
                executedScripts.add(scriptFile.scriptId());
            }
        };

        SchemaUpdateService service = new SchemaUpdateService(properties, changeLogStore, List.of(executor));

        service.runPendingMigrations("local", ServiceType.MARIADB);
        SchemaUpdateRollbackReport rollback = service.rollback("local", ServiceType.MARIADB, 1);

        assertThat(rollback.rolledBackCount()).isEqualTo(1);
        assertThat(rollback.rolledBackMigrations()).containsExactly("mariadb/V002__extra");
        assertThat(rollback.remainingAppliedCount()).isEqualTo(1);
        assertThat(executedScripts).contains("mariadb/V002__extra.down.sql");
    }

    @Test
    void runsServiceScopedScriptsInNumericSequence() throws IOException {
        Path scriptsRoot = tempDir.resolve("migrations");
        Path billingMaria = scriptsRoot.resolve("billing").resolve("mariadb");
        Files.createDirectories(billingMaria);

        Files.writeString(billingMaria.resolve("V2__second.up.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: second migration",
                "alter table t add column b int;"
        ));
        Files.writeString(billingMaria.resolve("V10__tenth.up.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: tenth migration",
                "alter table t add column c int;"
        ));
        Files.writeString(billingMaria.resolve("V1__first.up.sql"), String.join("\n",
                "-- @user: srimanth",
                "-- @intent: first migration",
                "create table t(id int);"
        ));

        SchemaUpdateProperties properties = new SchemaUpdateProperties();
        properties.setScriptsRoot(scriptsRoot.toString());

        List<String> executedScripts = new ArrayList<>();
        SchemaUpdateExecutor executor = new SchemaUpdateExecutor() {
            @Override
            public Set<ServiceType> supportedServiceTypes() {
                return Set.of(ServiceType.MARIADB);
            }

            @Override
            public boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile) {
                return kind == ServiceType.MARIADB && "sql".equals(scriptFile.extension());
            }

            @Override
            public void execute(SchemaUpdateUnit scriptFile) {
                executedScripts.add(scriptFile.scriptId());
            }
        };

        SchemaUpdateService service = new SchemaUpdateService(properties, new InMemoryChangeLogStore(), List.of(executor));
        service.runPendingMigrations("local", ServiceType.MARIADB, "billing");

        assertThat(executedScripts).containsExactly(
                "billing/mariadb/V1__first.up.sql",
                "billing/mariadb/V2__second.up.sql",
                "billing/mariadb/V10__tenth.up.sql"
        );
    }

    private static class InMemoryChangeLogStore implements SchemaUpdateChangeLogStore {
        private final List<ScriptExecutionRecord> records = new ArrayList<>();

        @Override
        public boolean isUpApplied(String targetId, ServiceType kind, String migrationId, String checksum) {
            boolean applied = false;
            for (ScriptExecutionRecord record : listRecords(targetId, kind)) {
                if (!record.migrationId().equals(migrationId) || record.status() != SchemaUpdateStatus.SUCCESS) {
                    continue;
                }
                if (record.direction() == SchemaUpdateDirection.UP) {
                    if (!record.checksum().equals(checksum)) {
                        throw new IllegalStateException("Checksum mismatch for " + migrationId);
                    }
                    applied = true;
                }
                if (record.direction() == SchemaUpdateDirection.DOWN) {
                    applied = false;
                }
            }
            return applied;
        }

        @Override
        public void recordExecution(String targetId, ServiceType kind, String migrationId, String scriptId, String checksum,
                                    String scriptUser, String scriptIntent,
                                    SchemaUpdateDirection direction, SchemaUpdateStatus status) {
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
        public List<ScriptExecutionRecord> listRecords(String targetId, ServiceType kind) {
            List<ScriptExecutionRecord> out = new ArrayList<>();
            for (ScriptExecutionRecord record : records) {
                if (record.targetId().equals(targetId) && record.serviceType() == kind) {
                    out.add(record);
                }
            }
            return out;
        }
    }
}
