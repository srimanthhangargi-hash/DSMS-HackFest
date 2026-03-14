package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.model.SchemaUpdateDirection;
import com.engati.dsms.migration.script.model.SchemaUpdateStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

class FileSchemaUpdateChangeLogStore implements SchemaUpdateChangeLogStore {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final Path changelogPath;

    FileSchemaUpdateChangeLogStore(String changelogFilePath) {
        this.changelogPath = Path.of(changelogFilePath);
    }

    @Override
    public synchronized boolean isUpApplied(String targetId, ServiceType kind, String migrationId, String checksum) {
        List<ScriptExecutionRecord> entries = listRecords(targetId, kind);
        boolean currentlyApplied = false;

        for (ScriptExecutionRecord entry : entries) {
            if (!entry.migrationId().equals(migrationId) || entry.status() != SchemaUpdateStatus.SUCCESS) {
                continue;
            }
            if (entry.direction() == SchemaUpdateDirection.UP) {
                if (!entry.checksum().equals(checksum)) {
                    throw new IllegalStateException("Script checksum changed after apply: " + migrationId
                            + ". Create a new migration file instead of editing old one.");
                }
                currentlyApplied = true;
            }
            if (entry.direction() == SchemaUpdateDirection.DOWN) {
                currentlyApplied = false;
            }
        }
        return currentlyApplied;
    }

    @Override
    public synchronized void recordExecution(
            String targetId,
            ServiceType kind,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            SchemaUpdateDirection direction,
            SchemaUpdateStatus status
    ) {
        List<ScriptExecutionRecord> entries = new ArrayList<>(readAll());
        entries.add(new ScriptExecutionRecord(
                targetId,
                kind,
                migrationId,
                scriptId,
                checksum,
                scriptUser,
                scriptIntent,
                direction,
                status,
                Instant.now().toString()
        ));
        writeAll(entries);
    }

    @Override
    public synchronized List<ScriptExecutionRecord> listRecords(String targetId, ServiceType kind) {
        return readAll().stream()
                .filter(entry -> entry.targetId().equals(targetId) && entry.serviceType() == kind)
                .toList();
    }

    private List<ScriptExecutionRecord> readAll() {
        if (!Files.exists(changelogPath)) {
            return Collections.emptyList();
        }
        try (InputStream input = Files.newInputStream(changelogPath)) {
            if (Files.size(changelogPath) == 0) {
                return Collections.emptyList();
            }
            return mapper.readValue(input, new TypeReference<>() {
            });
        } catch (IOException ex) {
            return Collections.emptyList();
        }
    }

    private void writeAll(List<ScriptExecutionRecord> entries) {
        try {
            Path parent = changelogPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (OutputStream out = Files.newOutputStream(changelogPath)) {
                mapper.writerWithDefaultPrettyPrinter().writeValue(out, entries);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to write changelog file: " + changelogPath, ex);
        }
    }
}
