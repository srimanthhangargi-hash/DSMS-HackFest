package com.engati.dsms.migration.script;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import com.engati.dsms.migration.script.engine.SchemaUpdateService;
import com.engati.dsms.migration.script.engine.SchemaUpdateStartupRunner;
import com.engati.dsms.migration.script.model.SchemaUpdateReport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SchemaUpdateStartupRunnerTest {

    @Test
    void runsForAllEnabledTargets() throws Exception {
        SchemaUpdateProperties properties = new SchemaUpdateProperties();
        properties.setEnabled(true);
        properties.setAutoRun(true);

        SchemaUpdateProperties.TargetConfig maria = new SchemaUpdateProperties.TargetConfig();
        maria.setEnabled(true);
        maria.setTargetId("team-a-maria");
        maria.setDatabaseKind(ServiceType.MARIADB);

        SchemaUpdateProperties.TargetConfig mongo = new SchemaUpdateProperties.TargetConfig();
        mongo.setEnabled(true);
        mongo.setTargetId("team-b-mongo");
        mongo.setDatabaseKind(ServiceType.MONGODB);

        properties.setTargets(List.of(maria, mongo));

        SchemaUpdateService service = mock(SchemaUpdateService.class);
        when(service.runPendingMigrations(eq("team-a-maria"), eq(ServiceType.MARIADB), eq("default")))
                .thenReturn(new SchemaUpdateReport(Instant.now(), "team-a-maria", ServiceType.MARIADB, 1, 0, List.of(), List.of()));
        when(service.runPendingMigrations(eq("team-b-mongo"), eq(ServiceType.MONGODB), eq("default")))
                .thenReturn(new SchemaUpdateReport(Instant.now(), "team-b-mongo", ServiceType.MONGODB, 1, 0, List.of(), List.of()));

        SchemaUpdateStartupRunner runner = new SchemaUpdateStartupRunner(properties, service);
        runner.run(new DefaultApplicationArguments(new String[0]));

        verify(service, times(1)).runPendingMigrations("team-a-maria", ServiceType.MARIADB, "default");
        verify(service, times(1)).runPendingMigrations("team-b-mongo", ServiceType.MONGODB, "default");
    }
}
