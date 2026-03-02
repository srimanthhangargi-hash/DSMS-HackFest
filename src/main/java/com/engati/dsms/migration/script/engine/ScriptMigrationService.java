package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import com.engati.dsms.migration.script.executor.ScriptExecutor;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;
import com.engati.dsms.migration.script.model.ScriptFile;
import com.engati.dsms.migration.script.model.ScriptMigrationReport;
import com.engati.dsms.migration.script.model.ScriptMetadata;
import com.engati.dsms.migration.script.model.ScriptRollbackReport;
import com.engati.dsms.migration.script.store.ScriptChangeLogStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ScriptMigrationService {

    private final ScriptMigrationProperties properties;
    private final ScriptChangeLogStore changeLogStore;
    private final List<ScriptExecutor> executors;
    private final ScriptMigrationLockProvider lockProvider;

    public ScriptMigrationService(
            ScriptMigrationProperties properties,
            ScriptChangeLogStore changeLogStore,
            List<ScriptExecutor> executors
    ) {
        this(properties, changeLogStore, executors, new NoOpScriptMigrationLockProvider());
    }

    @Autowired
    public ScriptMigrationService(
            ScriptMigrationProperties properties,
            ScriptChangeLogStore changeLogStore,
            List<ScriptExecutor> executors,
            ScriptMigrationLockProvider lockProvider
    ) {
        this.properties = properties;
        this.changeLogStore = changeLogStore;
        this.executors = List.copyOf(executors);
        this.lockProvider = lockProvider;
    }

    public ScriptMigrationReport runPendingMigrations(String targetId, DatabaseKind databaseKind) {
        if (!lockProvider.acquire(targetId, databaseKind)) {
            throw new IllegalStateException("Could not acquire migration lock for target=" + targetId + ", kind=" + databaseKind);
        }
        try {
            List<ScriptFile> scripts = discoverScripts(databaseKind, ScriptExecutionDirection.UP);
            List<String> applied = new ArrayList<>();
            List<String> skipped = new ArrayList<>();

            for (ScriptFile script : scripts) {
                if (changeLogStore.isUpApplied(targetId, databaseKind, script.migrationId(), script.checksum())) {
                    skipped.add(script.scriptId());
                    continue;
                }

                ScriptMetadata metadata = ScriptMetadataParser.parseRequired(script.path());
                ScriptExecutor executor = findExecutor(databaseKind, script);
                executor.execute(script);
                changeLogStore.recordExecution(
                        targetId,
                        databaseKind,
                        script.migrationId(),
                        script.scriptId(),
                        script.checksum(),
                        metadata.user(),
                        metadata.intent(),
                        ScriptExecutionDirection.UP,
                        ScriptExecutionStatus.SUCCESS
                );
                applied.add(script.scriptId());
            }

            return new ScriptMigrationReport(
                    Instant.now(),
                    targetId,
                    databaseKind,
                    applied.size(),
                    skipped.size(),
                    List.copyOf(applied),
                    List.copyOf(skipped)
            );
        } finally {
            lockProvider.release(targetId, databaseKind);
        }
    }

    public ScriptRollbackReport rollback(String targetId, DatabaseKind databaseKind, int steps) {
        if (!lockProvider.acquire(targetId, databaseKind)) {
            throw new IllegalStateException("Could not acquire rollback lock for target=" + targetId + ", kind=" + databaseKind);
        }
        try {
            if (steps <= 0) {
                throw new IllegalArgumentException("steps must be >= 1");
            }

            List<ScriptChangeLogStore.ScriptExecutionRecord> appliedStack = currentlyAppliedStack(targetId, databaseKind);
            if (appliedStack.isEmpty()) {
                return new ScriptRollbackReport(Instant.now(), targetId, databaseKind, steps, 0, 0, List.of());
            }

            List<ScriptFile> downScripts = discoverScripts(databaseKind, ScriptExecutionDirection.DOWN);
            Map<String, ScriptFile> downByMigrationId = new HashMap<>();
            for (ScriptFile script : downScripts) {
                ScriptFile existing = downByMigrationId.putIfAbsent(script.migrationId(), script);
                if (existing != null) {
                    throw new IllegalStateException("Duplicate down script for migration: " + script.migrationId());
                }
            }

            int limit = Math.min(steps, appliedStack.size());
            List<String> rolledBackMigrations = new ArrayList<>();

            for (int i = appliedStack.size() - 1; i >= appliedStack.size() - limit; i--) {
                ScriptChangeLogStore.ScriptExecutionRecord applied = appliedStack.get(i);
                ScriptFile downScript = downByMigrationId.get(applied.migrationId());
                if (downScript == null) {
                    throw new IllegalStateException("Missing down script for migration: " + applied.migrationId());
                }

                ScriptMetadata metadata = ScriptMetadataParser.parseRequired(downScript.path());
                ScriptExecutor executor = findExecutor(databaseKind, downScript);
                executor.execute(downScript);
                changeLogStore.recordExecution(
                        targetId,
                        databaseKind,
                        downScript.migrationId(),
                        downScript.scriptId(),
                        downScript.checksum(),
                        metadata.user(),
                        metadata.intent(),
                        ScriptExecutionDirection.DOWN,
                        ScriptExecutionStatus.SUCCESS
                );
                rolledBackMigrations.add(applied.migrationId());
            }

            int remainingApplied = appliedStack.size() - rolledBackMigrations.size();
            return new ScriptRollbackReport(
                    Instant.now(),
                    targetId,
                    databaseKind,
                    steps,
                    rolledBackMigrations.size(),
                    Math.max(remainingApplied, 0),
                    List.copyOf(rolledBackMigrations)
            );
        } finally {
            lockProvider.release(targetId, databaseKind);
        }
    }

    public ScriptMigrationReport runPendingFromConfig() {
        if (properties.getDatabaseKind() == null) {
            throw new IllegalStateException("Set dsms.script-migration.database-kind before running migrations");
        }
        return runPendingMigrations(properties.getTargetId(), properties.getDatabaseKind());
    }

    private List<ScriptChangeLogStore.ScriptExecutionRecord> currentlyAppliedStack(String targetId, DatabaseKind databaseKind) {
        List<ScriptChangeLogStore.ScriptExecutionRecord> records = changeLogStore.listRecords(targetId, databaseKind);
        Map<String, ScriptChangeLogStore.ScriptExecutionRecord> applied = new LinkedHashMap<>();

        for (ScriptChangeLogStore.ScriptExecutionRecord record : records) {
            if (record.status() != ScriptExecutionStatus.SUCCESS) {
                continue;
            }
            if (record.direction() == ScriptExecutionDirection.UP) {
                applied.remove(record.migrationId());
                applied.put(record.migrationId(), record);
            }
            if (record.direction() == ScriptExecutionDirection.DOWN) {
                applied.remove(record.migrationId());
            }
        }

        return new ArrayList<>(applied.values());
    }

    private ScriptExecutor findExecutor(DatabaseKind databaseKind, ScriptFile script) {
        return executors.stream()
                .filter(executor -> executor.supports(databaseKind, script))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No script executor for " + databaseKind + " and file " + script.path()));
    }

    private List<ScriptFile> discoverScripts(DatabaseKind databaseKind, ScriptExecutionDirection direction) {
        Path root = Path.of(properties.getScriptsRoot());
        Path dbFolder = root.resolve(databaseKind.name().toLowerCase());
        if (!Files.exists(dbFolder)) {
            return List.of();
        }

        try (var paths = Files.walk(dbFolder)) {
            return paths
                    .filter(Files::isRegularFile)
                    .map(path -> toScriptFile(root, path))
                    .filter(script -> script.direction() == direction)
                    .sorted(Comparator.comparing(ScriptFile::migrationId))
                    .toList();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to discover scripts in " + dbFolder, ex);
        }
    }

    private ScriptFile toScriptFile(Path root, Path path) {
        String scriptId = root.relativize(path).toString();
        ScriptExecutionDirection direction = direction(scriptId);
        String migrationId = migrationId(scriptId, direction);
        String extension = extension(path.getFileName().toString());
        String checksum = checksum(path);
        return new ScriptFile(migrationId, scriptId, path, checksum, extension, direction, null);
    }

    private ScriptExecutionDirection direction(String scriptId) {
        if (scriptId.contains(".down.")) {
            return ScriptExecutionDirection.DOWN;
        }
        return ScriptExecutionDirection.UP;
    }

    private String migrationId(String scriptId, ScriptExecutionDirection direction) {
        if (direction == ScriptExecutionDirection.DOWN) {
            return scriptId.replace(".down.", ".").replaceFirst("\\.[^.]+$", "");
        }

        if (scriptId.contains(".up.")) {
            return scriptId.replace(".up.", ".").replaceFirst("\\.[^.]+$", "");
        }

        return scriptId.replaceFirst("\\.[^.]+$", "");
    }

    private String extension(String filename) {
        int idx = filename.lastIndexOf('.');
        return idx < 0 ? "" : filename.substring(idx + 1).toLowerCase();
    }

    private String checksum(Path path) {
        try {
            byte[] bytes = Files.readAllBytes(path);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Failed to compute checksum for " + path, ex);
        }
    }

    private static final class NoOpScriptMigrationLockProvider implements ScriptMigrationLockProvider {
        @Override
        public boolean acquire(String targetId, DatabaseKind kind) {
            return true;
        }

        @Override
        public void release(String targetId, DatabaseKind kind) {
        }
    }
}
