package com.engati.dsms.migration;

import com.engati.dsms.migration.adapter.HBaseStyleMigrationAdapter;
import com.engati.dsms.migration.adapter.MongoStyleMigrationAdapter;
import com.engati.dsms.migration.adapter.SqlLikeMigrationAdapter;
import com.engati.dsms.migration.engine.InMemoryChangeSetHistoryStore;
import com.engati.dsms.migration.engine.MigrationAdapterRegistry;
import com.engati.dsms.migration.engine.MigrationEngine;
import com.engati.dsms.migration.loader.MigrationPlanLoader;
import com.engati.dsms.migration.model.ChangeSetStatus;
import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.model.MigrationRunResult;
import com.engati.dsms.migration.model.MigrationTarget;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MigrationEngineTest {

    private final MigrationPlanLoader loader = () -> new com.engati.dsms.migration.loader.YamlMigrationPlanLoader().loadAll();

    @Test
    void dryRunDoesNotPersistHistory() {
        MigrationEngine engine = engine();
        MigrationTarget target = new MigrationTarget("local-sql", DatabaseKind.MARIADB);

        MigrationRunResult first = engine.execute(target, true);
        MigrationRunResult second = engine.execute(target, true);

        assertThat(first.results()).anyMatch(result -> result.status() == ChangeSetStatus.APPLIED);
        assertThat(second.results()).anyMatch(result -> result.status() == ChangeSetStatus.APPLIED);
    }

    @Test
    void nonDryRunSkipsAlreadyAppliedChangeSets() {
        MigrationEngine engine = engine();
        MigrationTarget target = new MigrationTarget("prod-mongo", DatabaseKind.MONGODB);

        MigrationRunResult first = engine.execute(target, false);
        MigrationRunResult second = engine.execute(target, false);

        assertThat(first.results()).anyMatch(result -> result.status() == ChangeSetStatus.APPLIED);
        assertThat(second.results()).anyMatch(result -> result.status() == ChangeSetStatus.SKIPPED);
    }

    private MigrationEngine engine() {
        return new MigrationEngine(
                loader,
                new MigrationAdapterRegistry(java.util.List.of(
                        new SqlLikeMigrationAdapter(),
                        new MongoStyleMigrationAdapter(),
                        new HBaseStyleMigrationAdapter()
                )),
                new InMemoryChangeSetHistoryStore()
        );
    }
}
