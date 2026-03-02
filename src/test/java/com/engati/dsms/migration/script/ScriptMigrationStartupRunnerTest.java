package com.engati.dsms.migration.script;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import com.engati.dsms.migration.script.engine.ScriptMigrationService;
import com.engati.dsms.migration.script.engine.ScriptMigrationStartupRunner;
import com.engati.dsms.migration.script.model.ScriptMigrationReport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScriptMigrationStartupRunnerTest {

    @Test
    void runsForAllEnabledTargets() throws Exception {
        ScriptMigrationProperties properties = new ScriptMigrationProperties();
        properties.setEnabled(true);
        properties.setAutoRun(true);

        ScriptMigrationProperties.TargetConfig maria = new ScriptMigrationProperties.TargetConfig();
        maria.setEnabled(true);
        maria.setTargetId("team-a-maria");
        maria.setDatabaseKind(DatabaseKind.MARIADB);

        ScriptMigrationProperties.TargetConfig mongo = new ScriptMigrationProperties.TargetConfig();
        mongo.setEnabled(true);
        mongo.setTargetId("team-b-mongo");
        mongo.setDatabaseKind(DatabaseKind.MONGODB);

        properties.setTargets(List.of(maria, mongo));

        ScriptMigrationService service = mock(ScriptMigrationService.class);
        when(service.runPendingMigrations(eq("team-a-maria"), eq(DatabaseKind.MARIADB)))
                .thenReturn(new ScriptMigrationReport(Instant.now(), "team-a-maria", DatabaseKind.MARIADB, 1, 0, List.of(), List.of()));
        when(service.runPendingMigrations(eq("team-b-mongo"), eq(DatabaseKind.MONGODB)))
                .thenReturn(new ScriptMigrationReport(Instant.now(), "team-b-mongo", DatabaseKind.MONGODB, 1, 0, List.of(), List.of()));

        ScriptMigrationStartupRunner runner = new ScriptMigrationStartupRunner(properties, service);
        runner.run(new DefaultApplicationArguments(new String[0]));

        verify(service, times(1)).runPendingMigrations("team-a-maria", DatabaseKind.MARIADB);
        verify(service, times(1)).runPendingMigrations("team-b-mongo", DatabaseKind.MONGODB);
    }
}
