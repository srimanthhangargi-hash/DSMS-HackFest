package com.engati.dsms.migration.script.executor.hbase;

import com.engati.dsms.migration.script.executor.HBaseScriptExecutor;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptFile;
import com.engati.dsms.migration.script.model.ScriptMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HBaseScriptExecutorTest {

    @TempDir
    Path tempDir;

    @Test
    void routesKnownHbaseCommandsToHandlers() throws IOException {
        Path scriptPath = tempDir.resolve("V001__bootstrap.up.hbase");
        Files.writeString(scriptPath, String.join("\n",
                "# comment",
                "create_namespace 'customer_domain'",
                "create 'customer_domain:customer', 'profile', 'activity'",
                "disable 'customer_domain:customer'",
                "drop 'customer_domain:customer'",
                "drop_namespace 'customer_domain'"
        ));

        RecordingGateway gateway = new RecordingGateway();
        HBaseScriptExecutor executor = new HBaseScriptExecutor(List.of(
                new CreateNamespaceHandler(gateway),
                new DropNamespaceHandler(gateway),
                new CreateTableHandler(gateway),
                new DisableTableHandler(gateway),
                new DropTableHandler(gateway),
                new RawCommandHandler(gateway)
        ));

        ScriptFile scriptFile = new ScriptFile(
                "hbase/V001__bootstrap",
                "hbase/V001__bootstrap.up.hbase",
                scriptPath,
                "checksum",
                "hbase",
                ScriptExecutionDirection.UP,
                new ScriptMetadata("tester", "validate command handlers", null, null)
        );

        executor.execute(scriptFile);

        assertThat(gateway.events).containsExactly(
                "create_namespace:customer_domain",
                "create:customer_domain:customer:[profile, activity]",
                "disable:customer_domain:customer",
                "drop:customer_domain:customer",
                "drop_namespace:customer_domain"
        );
    }

    @Test
    void sendsUnknownCommandsToRawHandler() throws IOException {
        Path scriptPath = tempDir.resolve("V002__custom.up.hbase");
        Files.writeString(scriptPath, "status 'simple'\n");

        RecordingGateway gateway = new RecordingGateway();
        HBaseScriptExecutor executor = new HBaseScriptExecutor(List.of(new RawCommandHandler(gateway)));

        ScriptFile scriptFile = new ScriptFile(
                "hbase/V002__custom",
                "hbase/V002__custom.up.hbase",
                scriptPath,
                "checksum",
                "hbase",
                ScriptExecutionDirection.UP,
                new ScriptMetadata("tester", "validate raw fallback", null, null)
        );

        executor.execute(scriptFile);

        assertThat(gateway.events).containsExactly("raw:status 'simple'");
    }

    private static class RecordingGateway implements HBaseAdminGateway {
        private final List<String> events = new ArrayList<>();

        @Override
        public void createNamespace(String namespace) {
            events.add("create_namespace:" + namespace);
        }

        @Override
        public void dropNamespace(String namespace) {
            events.add("drop_namespace:" + namespace);
        }

        @Override
        public void createTable(String table, List<String> columnFamilies) {
            events.add("create:" + table + ":" + columnFamilies);
        }

        @Override
        public void disableTable(String table) {
            events.add("disable:" + table);
        }

        @Override
        public void dropTable(String table) {
            events.add("drop:" + table);
        }

        @Override
        public void runRaw(String command) {
            events.add("raw:" + command);
        }
    }
}
