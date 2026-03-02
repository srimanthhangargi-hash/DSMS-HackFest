package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.config.ScriptMigrationProperties;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class FileScriptChangeLogStore implements ScriptChangeLogStore {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final Path changelogPath;

    public FileScriptChangeLogStore(ScriptMigrationProperties properties) {
        this.changelogPath = Path.of(properties.getChangelogFile());
    }

    @Override
    public synchronized boolean isUpApplied(String targetId, DatabaseKind kind, String migrationId, String checksum) {
        List<ScriptExecutionRecord> entries = listRecords(targetId, kind);
        boolean currentlyApplied = false;

        for (ScriptExecutionRecord entry : entries) {
            if (!entry.migrationId().equals(migrationId) || entry.status() != ScriptExecutionStatus.SUCCESS) {
                continue;
            }

            if (entry.direction() == ScriptExecutionDirection.UP) {
                if (!entry.checksum().equals(checksum)) {
                    throw new IllegalStateException("Script checksum changed after apply: " + migrationId
                            + ". Create a new migration file instead of editing old one.");
                }
                currentlyApplied = true;
            }

            if (entry.direction() == ScriptExecutionDirection.DOWN) {
                currentlyApplied = false;
            }
        }

        return currentlyApplied;
    }

    @Override
    public synchronized void recordExecution(
            String targetId,
            DatabaseKind kind,
            String migrationId,
            String scriptId,
            String checksum,
            String scriptUser,
            String scriptIntent,
            ScriptExecutionDirection direction,
            ScriptExecutionStatus status
    ) {
        List<ScriptExecutionRecord> entries = readAll();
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
    public synchronized List<ScriptExecutionRecord> listRecords(String targetId, DatabaseKind kind) {
        return readAll().stream()
                .filter(entry -> entry.targetId().equals(targetId) && entry.databaseKind() == kind)
                .toList();
    }

    private List<ScriptExecutionRecord> readAll() {
        if (!Files.exists(changelogPath)) {
            return new ArrayList<>();
        }

        try (InputStream input = Files.newInputStream(changelogPath)) {
            if (Files.size(changelogPath) == 0) {
                return new ArrayList<>();
            }
            return mapper.readValue(input, new TypeReference<>() {
            });
        } catch (IOException ex) {
            return new ArrayList<>();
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
