package com.engati.dsms.migration.engine;

import com.engati.dsms.migration.loader.MigrationPlanLoader;
import com.engati.dsms.migration.model.ChangeSetResult;
import com.engati.dsms.migration.model.ChangeSetStatus;
import com.engati.dsms.migration.model.MigrationChangeSet;
import com.engati.dsms.migration.model.MigrationOperation;
import com.engati.dsms.migration.model.MigrationPlan;
import com.engati.dsms.migration.model.MigrationRunResult;
import com.engati.dsms.migration.model.MigrationTarget;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class MigrationEngine {

    private final MigrationPlanLoader planLoader;
    private final MigrationAdapterRegistry adapterRegistry;
    private final ChangeSetHistoryStore historyStore;

    public MigrationEngine(
            MigrationPlanLoader planLoader,
            MigrationAdapterRegistry adapterRegistry,
            ChangeSetHistoryStore historyStore
    ) {
        this.planLoader = planLoader;
        this.adapterRegistry = adapterRegistry;
        this.historyStore = historyStore;
    }

    public MigrationRunResult execute(MigrationTarget target, boolean dryRun) {
        MigrationAdapter adapter = adapterRegistry.forKind(target.databaseKind());
        List<MigrationPlan> plans = planLoader.loadAll();
        List<ChangeSetResult> results = new ArrayList<>();

        for (MigrationPlan plan : plans) {
            for (MigrationChangeSet changeSet : plan.changeSets()) {
                if (!changeSet.appliesTo(target.databaseKind())) {
                    results.add(new ChangeSetResult(plan.id(), changeSet.id(), ChangeSetStatus.IGNORED, List.of()));
                    continue;
                }

                if (historyStore.wasApplied(target, changeSet.id())) {
                    results.add(new ChangeSetResult(plan.id(), changeSet.id(), ChangeSetStatus.SKIPPED, List.of()));
                    continue;
                }

                List<String> statements = new ArrayList<>();
                for (MigrationOperation operation : changeSet.operations()) {
                    statements.addAll(adapter.toNativeStatements(operation));
                }

                if (!dryRun) {
                    historyStore.markApplied(target, changeSet.id());
                }

                results.add(new ChangeSetResult(plan.id(), changeSet.id(), ChangeSetStatus.APPLIED, List.copyOf(statements)));
            }
        }

        return new MigrationRunResult(Instant.now(), target.targetId(), target.databaseKind(), dryRun, List.copyOf(results));
    }
}
