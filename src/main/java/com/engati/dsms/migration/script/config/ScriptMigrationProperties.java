package com.engati.dsms.migration.script.config;

import com.engati.dsms.migration.model.DatabaseKind;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "dsms.script-migration")
public class ScriptMigrationProperties {

    private boolean enabled = true;
    private boolean autoRun = true;
    private boolean continueOnError = false;
    private boolean lockEnabled = true;
    private String scriptsRoot = "migrations";
    private String targetId = "local";
    private DatabaseKind databaseKind;
    private String changelogFile = ".dsms/changelog.json";
    private ScriptChangeLogBackend changelogBackend = ScriptChangeLogBackend.FILE;
    private List<TargetConfig> targets = new ArrayList<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isAutoRun() {
        return autoRun;
    }

    public void setAutoRun(boolean autoRun) {
        this.autoRun = autoRun;
    }

    public String getScriptsRoot() {
        return scriptsRoot;
    }

    public void setScriptsRoot(String scriptsRoot) {
        this.scriptsRoot = scriptsRoot;
    }

    public boolean isContinueOnError() {
        return continueOnError;
    }

    public void setContinueOnError(boolean continueOnError) {
        this.continueOnError = continueOnError;
    }

    public boolean isLockEnabled() {
        return lockEnabled;
    }

    public void setLockEnabled(boolean lockEnabled) {
        this.lockEnabled = lockEnabled;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public DatabaseKind getDatabaseKind() {
        return databaseKind;
    }

    public void setDatabaseKind(DatabaseKind databaseKind) {
        this.databaseKind = databaseKind;
    }

    public String getChangelogFile() {
        return changelogFile;
    }

    public void setChangelogFile(String changelogFile) {
        this.changelogFile = changelogFile;
    }

    public ScriptChangeLogBackend getChangelogBackend() {
        return changelogBackend;
    }

    public void setChangelogBackend(ScriptChangeLogBackend changelogBackend) {
        this.changelogBackend = changelogBackend == null ? ScriptChangeLogBackend.FILE : changelogBackend;
    }

    public List<TargetConfig> getTargets() {
        return targets;
    }

    public void setTargets(List<TargetConfig> targets) {
        this.targets = targets == null ? new ArrayList<>() : new ArrayList<>(targets);
    }

    public List<ResolvedTarget> resolvedTargets() {
        List<ResolvedTarget> resolved = new ArrayList<>();

        for (TargetConfig target : targets) {
            if (target == null || !target.isEnabled()) {
                continue;
            }
            if (isBlank(target.getTargetId()) || target.getDatabaseKind() == null) {
                throw new IllegalStateException("Each dsms.script-migration.targets entry must define target-id and database-kind");
            }
            resolved.add(new ResolvedTarget(target.getTargetId(), target.getDatabaseKind()));
        }

        if (!resolved.isEmpty()) {
            return List.copyOf(resolved);
        }

        if (databaseKind == null) {
            throw new IllegalStateException(
                    "Set either dsms.script-migration.database-kind (legacy) or dsms.script-migration.targets[*].database-kind"
            );
        }

        return List.of(new ResolvedTarget(targetId, databaseKind));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static class TargetConfig {
        private boolean enabled = true;
        private String targetId;
        private DatabaseKind databaseKind;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getTargetId() {
            return targetId;
        }

        public void setTargetId(String targetId) {
            this.targetId = targetId;
        }

        public DatabaseKind getDatabaseKind() {
            return databaseKind;
        }

        public void setDatabaseKind(DatabaseKind databaseKind) {
            this.databaseKind = databaseKind;
        }
    }

    public record ResolvedTarget(String targetId, DatabaseKind databaseKind) {
    }
}
