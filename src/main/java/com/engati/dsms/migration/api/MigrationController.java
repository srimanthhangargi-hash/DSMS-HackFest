package com.engati.dsms.migration.api;

import com.engati.dsms.migration.engine.MigrationEngine;
import com.engati.dsms.migration.loader.MigrationPlanLoader;
import com.engati.dsms.migration.model.MigrationPlan;
import com.engati.dsms.migration.model.MigrationRunRequest;
import com.engati.dsms.migration.model.MigrationRunResult;
import com.engati.dsms.migration.model.MigrationTarget;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/migrations")
public class MigrationController {

    private final MigrationPlanLoader planLoader;
    private final MigrationEngine migrationEngine;

    public MigrationController(MigrationPlanLoader planLoader, MigrationEngine migrationEngine) {
        this.planLoader = planLoader;
        this.migrationEngine = migrationEngine;
    }

    @GetMapping("/plans")
    public List<MigrationPlan> plans() {
        return planLoader.loadAll();
    }

    @PostMapping("/run")
    public MigrationRunResult run(@Valid @RequestBody MigrationRunRequest request) {
        MigrationTarget target = new MigrationTarget(request.targetId(), request.databaseKind());
        return migrationEngine.execute(target, request.dryRun());
    }
}
