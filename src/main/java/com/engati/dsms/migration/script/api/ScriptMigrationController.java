package com.engati.dsms.migration.script.api;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.engine.ScriptMigrationService;
import com.engati.dsms.migration.script.model.ScriptMigrationReport;
import com.engati.dsms.migration.script.model.ScriptRollbackReport;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/script-migrations")
public class ScriptMigrationController {

    private final ScriptMigrationService scriptMigrationService;

    public ScriptMigrationController(ScriptMigrationService scriptMigrationService) {
        this.scriptMigrationService = scriptMigrationService;
    }

    @PostMapping("/run")
    public ScriptMigrationReport run(
            @RequestParam @NotBlank String targetId,
            @RequestParam @NotNull DatabaseKind databaseKind
    ) {
        return scriptMigrationService.runPendingMigrations(targetId, databaseKind);
    }

    @PostMapping("/rollback")
    public ScriptRollbackReport rollback(
            @RequestParam @NotBlank String targetId,
            @RequestParam @NotNull DatabaseKind databaseKind,
            @RequestParam(defaultValue = "1") int steps
    ) {
        return scriptMigrationService.rollback(targetId, databaseKind, steps);
    }
}
