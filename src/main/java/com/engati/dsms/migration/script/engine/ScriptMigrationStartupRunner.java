package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class ScriptMigrationStartupRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ScriptMigrationStartupRunner.class);

    private final ScriptMigrationProperties properties;
    private final ScriptMigrationService migrationService;

    public ScriptMigrationStartupRunner(
            ScriptMigrationProperties properties,
            ScriptMigrationService migrationService
    ) {
        this.properties = properties;
        this.migrationService = migrationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled() || !properties.isAutoRun()) {
            log.info("Script migration is disabled. enabled={}, autoRun={}", properties.isEnabled(), properties.isAutoRun());
            return;
        }

        for (var target : properties.resolvedTargets()) {
            try {
                var report = migrationService.runPendingMigrations(target.targetId(), target.databaseKind());
                log.info("Script migration completed for target={} kind={} applied={} skipped={}",
                        report.targetId(), report.databaseKind(), report.appliedCount(), report.skippedCount());
            } catch (Exception ex) {
                if (!properties.isContinueOnError()) {
                    throw ex;
                }
                log.error("Script migration failed for target={} kind={}, continuing because continue-on-error=true",
                        target.targetId(), target.databaseKind(), ex);
            }
        }
    }
}
