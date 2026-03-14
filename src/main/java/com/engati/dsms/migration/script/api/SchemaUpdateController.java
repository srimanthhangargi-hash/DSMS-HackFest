package com.engati.dsms.migration.script.api;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.engine.SchemaUpdateService;
import com.engati.dsms.migration.script.model.SchemaUpdateReport;
import com.engati.dsms.migration.script.model.SchemaUpdateRollbackReport;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/schema-updates")
public class SchemaUpdateController {

    private final SchemaUpdateService scriptMigrationService;

    public SchemaUpdateController(SchemaUpdateService scriptMigrationService) {
        this.scriptMigrationService = scriptMigrationService;
    }

    @PostMapping("/run")
    public SchemaUpdateReport run(
            @RequestParam @NotBlank String targetId,
            @RequestParam @NotNull ServiceType serviceType,
            @RequestParam(required = false) String service
    ) {
        return scriptMigrationService.runPendingMigrations(targetId, serviceType, service);
    }

    @PostMapping("/rollback")
    public SchemaUpdateRollbackReport rollback(
            @RequestParam @NotBlank String targetId,
            @RequestParam @NotNull ServiceType serviceType,
            @RequestParam(defaultValue = "1") int steps,
            @RequestParam(required = false) String service
    ) {
        return scriptMigrationService.rollback(targetId, serviceType, steps, service);
    }
}
