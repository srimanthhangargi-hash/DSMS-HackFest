package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import com.engati.dsms.migration.script.executor.SchemaUpdateExecutor;
import com.engati.dsms.migration.script.model.SchemaUpdateDirection;
import com.engati.dsms.migration.script.model.SchemaUpdateStatus;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;
import com.engati.dsms.migration.script.model.SchemaUpdateReport;
import com.engati.dsms.migration.script.model.SchemaUpdateMetadata;
import com.engati.dsms.migration.script.model.SchemaUpdateRollbackReport;
import com.engati.dsms.migration.script.store.SchemaUpdateChangeLogStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SchemaUpdateService {

    private static final Pattern VERSION_PREFIX = Pattern.compile("^[Vv]?(\\d+)");

    private final SchemaUpdateProperties properties;
    private final SchemaUpdateChangeLogStore changeLogStore;
    private final Map<ServiceType, SchemaUpdateExecutor> executorsByServiceType;
    private final SchemaUpdateLockProvider lockProvider;

    public SchemaUpdateService(
            SchemaUpdateProperties properties,
            SchemaUpdateChangeLogStore changeLogStore,
            List<SchemaUpdateExecutor> executors
    ) {
        this(properties, changeLogStore, executors, new NoOpSchemaUpdateLockProvider());
    }

    @Autowired
    public SchemaUpdateService(
            SchemaUpdateProperties properties,
            SchemaUpdateChangeLogStore changeLogStore,
            List<SchemaUpdateExecutor> executors,
            SchemaUpdateLockProvider lockProvider
    ) {
        this.properties = properties;
        this.changeLogStore = changeLogStore;
        this.executorsByServiceType = buildExecutorMap(executors);
        this.lockProvider = lockProvider;
    }

    public SchemaUpdateReport runPendingMigrations(String targetId, ServiceType serviceType) {
        return runPendingMigrations(targetId, serviceType, null);
    }

    public SchemaUpdateReport runPendingMigrations(SchemaUpdateProperties.ResolvedService target) {
        return runPendingMigrations(target.serviceId(), target.serviceType(), target.service());
    }

    public SchemaUpdateReport runPendingMigrations(String targetId, ServiceType serviceType, String service) {
        return withLock(
                targetId,
                serviceType,
                "migration",
                () -> {
            List<SchemaUpdateUnit> scripts = discoverScripts(serviceType, SchemaUpdateDirection.UP, service);
            Map<String, String> appliedChecksums = currentlyAppliedChecksums(targetId, serviceType);
            List<String> applied = new ArrayList<>();
            List<String> skipped = new ArrayList<>();

            for (SchemaUpdateUnit script : scripts) {
                String existingChecksum = appliedChecksums.get(script.migrationId());
                if (Objects.nonNull(existingChecksum)) {
                    if (!existingChecksum.equals(script.checksum())) {
                        throw new IllegalStateException("Script checksum changed after apply: " + script.migrationId()
                                + ". Create a new migration file instead of editing old one.");
                    }
                    skipped.add(script.scriptId());
                    continue;
                }

                SchemaUpdateMetadata metadata = SchemaUpdateMetadataParser.parseRequired(script.path());
                executeAndRecordSuccess(
                        targetId,
                        serviceType,
                        script,
                        metadata.user(),
                        metadata.intent(),
                        SchemaUpdateDirection.UP
                );
                applied.add(script.scriptId());
                appliedChecksums.put(script.migrationId(), script.checksum());
            }

            return new SchemaUpdateReport(
                    Instant.now(),
                    targetId,
                    serviceType,
                    applied.size(),
                    skipped.size(),
                    List.copyOf(applied),
                    List.copyOf(skipped)
            );
                }
        );
    }

    public SchemaUpdateRollbackReport rollback(String targetId, ServiceType serviceType, int steps) {
        return rollback(targetId, serviceType, steps, null);
    }

    public SchemaUpdateRollbackReport rollback(String targetId, ServiceType serviceType, int steps, String service) {
        return withLock(
                targetId,
                serviceType,
                "rollback",
                () -> {
            if (steps <= 0) {
                throw new IllegalArgumentException("steps must be >= 1");
            }

            List<SchemaUpdateChangeLogStore.ScriptExecutionRecord> appliedStack = currentlyAppliedStack(targetId, serviceType);
            if (appliedStack.isEmpty()) {
                return new SchemaUpdateRollbackReport(Instant.now(), targetId, serviceType, steps, 0, 0, List.of());
            }

            List<SchemaUpdateUnit> downScripts = discoverScripts(serviceType, SchemaUpdateDirection.DOWN, service);
            Map<String, SchemaUpdateUnit> downByMigrationId = new HashMap<>();
            for (SchemaUpdateUnit script : downScripts) {
                SchemaUpdateUnit existing = downByMigrationId.putIfAbsent(script.migrationId(), script);
                if (existing != null) {
                    throw new IllegalStateException("Duplicate down script for migration: " + script.migrationId());
                }
            }

            int limit = Math.min(steps, appliedStack.size());
            List<String> rolledBackMigrations = new ArrayList<>();

            for (int i = appliedStack.size() - 1; i >= appliedStack.size() - limit; i--) {
                SchemaUpdateChangeLogStore.ScriptExecutionRecord applied = appliedStack.get(i);
                SchemaUpdateUnit downScript = downByMigrationId.get(applied.migrationId());
                if (downScript == null) {
                    throw new IllegalStateException("Missing down script for migration: " + applied.migrationId());
                }

                SchemaUpdateMetadata metadata = SchemaUpdateMetadataParser.parseRequired(downScript.path());
                executeAndRecordSuccess(
                        targetId,
                        serviceType,
                        downScript,
                        metadata.user(),
                        metadata.intent(),
                        SchemaUpdateDirection.DOWN
                );
                rolledBackMigrations.add(applied.migrationId());
            }

            int remainingApplied = appliedStack.size() - rolledBackMigrations.size();
            return new SchemaUpdateRollbackReport(
                    Instant.now(),
                    targetId,
                    serviceType,
                    steps,
                    rolledBackMigrations.size(),
                    Math.max(remainingApplied, 0),
                    List.copyOf(rolledBackMigrations)
            );
                }
        );
    }

    public SchemaUpdateReport runPendingFromConfig() {
        if (properties.getDatabaseKind() == null) {
            throw new IllegalStateException("Set dsms.schema-update.database-kind before running migrations");
        }
        return runPendingMigrations(properties.getTargetId(), properties.getDatabaseKind(), "default");
    }

    private List<SchemaUpdateChangeLogStore.ScriptExecutionRecord> currentlyAppliedStack(String targetId, ServiceType serviceType) {
        List<SchemaUpdateChangeLogStore.ScriptExecutionRecord> records = changeLogStore.listRecords(targetId, serviceType);
        Map<String, SchemaUpdateChangeLogStore.ScriptExecutionRecord> applied = new LinkedHashMap<>();

        for (SchemaUpdateChangeLogStore.ScriptExecutionRecord record : records) {
            if (record.status() != SchemaUpdateStatus.SUCCESS) {
                continue;
            }
            if (record.direction() == SchemaUpdateDirection.UP) {
                applied.remove(record.migrationId());
                applied.put(record.migrationId(), record);
            }
            if (record.direction() == SchemaUpdateDirection.DOWN) {
                applied.remove(record.migrationId());
            }
        }

        return new ArrayList<>(applied.values());
    }

    private Map<String, String> currentlyAppliedChecksums(String targetId, ServiceType serviceType) {
        List<SchemaUpdateChangeLogStore.ScriptExecutionRecord> records = changeLogStore.listRecords(targetId, serviceType);
        Map<String, String> appliedChecksums = new HashMap<>();

        for (SchemaUpdateChangeLogStore.ScriptExecutionRecord record : records) {
            if (record.status() != SchemaUpdateStatus.SUCCESS) {
                continue;
            }
            if (record.direction() == SchemaUpdateDirection.UP) {
                appliedChecksums.put(record.migrationId(), record.checksum());
                continue;
            }
            if (record.direction() == SchemaUpdateDirection.DOWN) {
                appliedChecksums.remove(record.migrationId());
            }
        }

        return appliedChecksums;
    }

    private SchemaUpdateExecutor findExecutor(ServiceType serviceType, SchemaUpdateUnit script) {
        SchemaUpdateExecutor executor = executorsByServiceType.get(serviceType);
        if (executor == null) {
            throw new IllegalStateException("No script executor registered for " + serviceType);
        }
        if (!executor.supports(serviceType, script)) {
            throw new IllegalStateException(
                    "Executor for " + serviceType + " does not support file " + script.path()
            );
        }
        return executor;
    }

    private void executeAndRecordSuccess(
            String targetId,
            ServiceType serviceType,
            SchemaUpdateUnit script,
            String scriptUser,
            String scriptIntent,
            SchemaUpdateDirection direction
    ) {
        SchemaUpdateExecutor executor = findExecutor(serviceType, script);
        executor.execute(script);
        changeLogStore.recordExecution(
                targetId,
                serviceType,
                script.migrationId(),
                script.scriptId(),
                script.checksum(),
                scriptUser,
                scriptIntent,
                direction,
                SchemaUpdateStatus.SUCCESS
        );
    }

    private <T> T withLock(String targetId, ServiceType serviceType, String operation, Supplier<T> action) {
        if (!lockProvider.acquire(targetId, serviceType)) {
            throw new IllegalStateException(
                    "Could not acquire " + operation + " lock for target=" + targetId + ", kind=" + serviceType
            );
        }
        try {
            return action.get();
        } finally {
            lockProvider.release(targetId, serviceType);
        }
    }

    private List<SchemaUpdateUnit> discoverScripts(ServiceType serviceType, SchemaUpdateDirection direction, String service) {
        Path root = Path.of(properties.getScriptsRoot());
        Path dbFolder = databaseFolder(root, serviceType, service);
        if (!Files.exists(dbFolder)) {
            return List.of();
        }

        try (var paths = Files.walk(dbFolder)) {
            List<SchemaUpdateUnit> scripts = paths
                    .filter(Files::isRegularFile)
                    .map(path -> toSchemaUpdateUnit(root, path))
                    .filter(script -> script.direction() == direction)//Only send back the scripts of the direction I am interested in
                    .sorted(this::compareScriptOrder)
                    .toList();
            validateNoDuplicateMigrationIds(scripts, direction, dbFolder);
            return scripts;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to discover scripts in " + dbFolder, ex);
        }
    }

    private Path databaseFolder(Path root, ServiceType serviceType, String service) {
        String normalizedService = normalizeService(service);
        if ("default".equals(normalizedService)) {
            return root.resolve(serviceType.name().toLowerCase());
        }
        return root.resolve(normalizedService).resolve(serviceType.name().toLowerCase());
    }

    private SchemaUpdateUnit toSchemaUpdateUnit(Path root, Path path) {
        String scriptId = root.relativize(path).toString();
        SchemaUpdateDirection direction = direction(scriptId);
        String migrationId = migrationId(scriptId, direction);
        String extension = extension(path.getFileName().toString());
        String checksum = checksum(path);
        return new SchemaUpdateUnit(migrationId, scriptId, path, checksum, extension, direction, null);
    }

    private SchemaUpdateDirection direction(String scriptId) {
        if (scriptId.contains(".down.")) {
            return SchemaUpdateDirection.DOWN;
        }
        return SchemaUpdateDirection.UP;
    }

    private String migrationId(String scriptId, SchemaUpdateDirection direction) {
        if (direction == SchemaUpdateDirection.DOWN) {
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

    //Some kind of comparater made it complicated for no reason.
    private int compareScriptOrder(SchemaUpdateUnit left, SchemaUpdateUnit right) {
        long leftVersion = extractLeadingVersion(left.migrationId());
        long rightVersion = extractLeadingVersion(right.migrationId());
        int byVersion = Long.compare(leftVersion, rightVersion);
        if (byVersion != 0) {
            return byVersion;
        }
        return left.migrationId().compareTo(right.migrationId());
    }

    private long extractLeadingVersion(String migrationId) {
        String filename = migrationId.substring(migrationId.lastIndexOf('/') + 1);
        Matcher matcher = VERSION_PREFIX.matcher(filename);
        if (matcher.find()) {
            try {
                return Long.parseLong(matcher.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return Long.MAX_VALUE;
    }

    private void validateNoDuplicateMigrationIds(
            List<SchemaUpdateUnit> scripts,
            SchemaUpdateDirection direction,
            Path dbFolder
    ) {
        Map<String, SchemaUpdateUnit> byMigrationId = new HashMap<>();
        for (SchemaUpdateUnit script : scripts) {
            SchemaUpdateUnit existing = byMigrationId.putIfAbsent(script.migrationId(), script);
            if (existing != null) {
                throw new IllegalStateException(
                        "Duplicate " + direction.name().toLowerCase() + " script migrationId '" + script.migrationId()
                                + "' in " + dbFolder
                );
            }
        }
    }

    private String normalizeService(String service) {
        if (service == null || service.isBlank()) {
            return "default";
        }
        return service.trim();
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

    private static final class NoOpSchemaUpdateLockProvider implements SchemaUpdateLockProvider {
        @Override
        public boolean acquire(String targetId, ServiceType kind) {
            return true;
        }

        @Override
        public void release(String targetId, ServiceType kind) {
        }
    }

    private Map<ServiceType, SchemaUpdateExecutor> buildExecutorMap(List<SchemaUpdateExecutor> executors) {
        Map<ServiceType, SchemaUpdateExecutor> mapping = new EnumMap<>(ServiceType.class);
        for (SchemaUpdateExecutor executor : List.copyOf(executors)) {
            for (ServiceType serviceType : executor.supportedServiceTypes()) {
                SchemaUpdateExecutor existing = mapping.putIfAbsent(serviceType, executor);
                if (existing != null && existing != executor) {
                    throw new IllegalStateException(
                            "Multiple script executors registered for " + serviceType
                    );
                }
            }
        }
        return Map.copyOf(mapping);
    }
}
