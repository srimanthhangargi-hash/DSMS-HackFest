package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SchemaUpdateStartupRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpdateStartupRunner.class);

    private final SchemaUpdateProperties properties;
    private final SchemaUpdateService migrationService;

    public SchemaUpdateStartupRunner(
            SchemaUpdateProperties properties,
            SchemaUpdateService migrationService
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

        //For each service like maria, mongo etc we will do it.
        for (var target : properties.resolvedTargets()) {
            try {
                //Start point for each service
                var report = migrationService.runPendingMigrations(target.serviceId(), target.serviceType(), target.service());
                //End of migration for that service
                log.info("Script migration completed for service={} target={} kind={} applied={} skipped={}",
                        target.service(), report.targetId(), report.serviceType(), report.appliedCount(), report.skippedCount());
            } catch (Exception ex) {
                if (!properties.isContinueOnError()) {
                    throw ex;
                }
                log.error("Script migration failed for service={} target={} kind={}, continuing because continue-on-error=true",
                        target.service(), target.serviceId(), target.serviceType(), ex);
            }
        }
    }
}
