package com.engati.dsms.migration.script.config;

import com.engati.dsms.migration.model.ServiceType;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@ConfigurationProperties(prefix = "dsms.schema-update")
public class SchemaUpdateProperties {

    private boolean enabled = true;
    private boolean autoRun = true;
    private boolean continueOnError = false;
    private boolean lockEnabled = true;
    private boolean useTempFileChangelog = false;
    private String scriptsRoot = "migrations";
    private String tempChangelogFile = ".dsms/schema-update-changelog-test.json";
    private String targetId = "local";
    private ServiceType serviceType;
    private Toggle maria = new Toggle();
    private Toggle mariadb = new Toggle();
    private Toggle clickhouse = new Toggle();
    private Toggle mongodb = new Toggle();
    private Toggle kafka = new Toggle();
    private List<String> includeServices = new ArrayList<>();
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

    public boolean isUseTempFileChangelog() {
        return useTempFileChangelog;
    }

    public void setUseTempFileChangelog(boolean useTempFileChangelog) {
        this.useTempFileChangelog = useTempFileChangelog;
    }

    public String getTempChangelogFile() {
        return tempChangelogFile;
    }

    public void setTempChangelogFile(String tempChangelogFile) {
        this.tempChangelogFile = tempChangelogFile;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public ServiceType getDatabaseKind() {
        return serviceType;
    }

    public void setDatabaseKind(ServiceType serviceType) {
        this.serviceType = serviceType;
    }

    public Toggle getMaria() {
        return maria;
    }

    public void setMaria(Toggle maria) {
        this.maria = maria == null ? new Toggle() : maria;
    }

    public Toggle getMariadb() {
        return mariadb;
    }

    public void setMariadb(Toggle mariadb) {
        this.mariadb = mariadb == null ? new Toggle() : mariadb;
    }

    public Toggle getClickhouse() {
        return clickhouse;
    }

    public void setClickhouse(Toggle clickhouse) {
        this.clickhouse = clickhouse == null ? new Toggle() : clickhouse;
    }

    public Toggle getMongodb() {
        return mongodb;
    }

    public void setMongodb(Toggle mongodb) {
        this.mongodb = mongodb == null ? new Toggle() : mongodb;
    }

    public Toggle getKafka() {
        return kafka;
    }

    public void setKafka(Toggle kafka) {
        this.kafka = kafka == null ? new Toggle() : kafka;
    }

    public List<String> getIncludeServices() {
        return includeServices;
    }

    public void setIncludeServices(List<String> includeServices) {
        this.includeServices = includeServices == null ? new ArrayList<>() : new ArrayList<>(includeServices);
    }

    public List<TargetConfig> getTargets() {
        return targets;
    }

    public void setTargets(List<TargetConfig> targets) {
        this.targets = targets == null ? new ArrayList<>() : new ArrayList<>(targets);
    }

    public List<ResolvedService> resolvedTargets() {
        List<ResolvedService> resolved = new ArrayList<>();
        Set<String> serviceFilter = includeServices.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        for (TargetConfig target : targets) {
            if (target == null || !target.isEnabled()) {
                continue;
            }
            if (isBlank(target.getTargetId()) || target.getDatabaseKind() == null) {
                throw new IllegalStateException("Each dsms.schema-update.targets entry must define target-id and service-kind");
            }
            if (!isServiceEnabled(target.getDatabaseKind())) {
                continue;
            }
            String service = normalizeService(target.getService());
            if (!serviceFilter.isEmpty() && !serviceFilter.contains(service.toLowerCase(Locale.ROOT))) {
                continue;
            }
            resolved.add(new ResolvedService(
                    target.getTargetId(),
                    target.getDatabaseKind(),
                    service,
                    target.getOrder()
            ));
        }

        if (!resolved.isEmpty()) {
            return resolved.stream()
                    .sorted(Comparator
                            .comparingInt(ResolvedService::order)
                            .thenComparing(ResolvedService::service)
                            .thenComparing(ResolvedService::serviceId)
                            .thenComparing(target -> target.serviceType().name()))
                    .toList();
        }

        if (serviceType == null) {
            throw new IllegalStateException(
                    "Set either dsms.schema-update.database-kind (legacy) or dsms.schema-update.targets[*].database-kind"
            );
        }
        if (!isServiceEnabled(serviceType)) {
            return List.of();
        }

        return List.of(new ResolvedService(targetId, serviceType, "default", 0));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static class TargetConfig {
        private boolean enabled = true;
        private String targetId;
        private ServiceType serviceType;
        private String service = "default";
        private int order = 0;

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

        public ServiceType getDatabaseKind() {
            return serviceType;
        }

        public void setDatabaseKind(ServiceType serviceType) {
            this.serviceType = serviceType;
        }

        public String getService() {
            return service;
        }

        public void setService(String service) {
            this.service = service;
        }

        public int getOrder() {
            return order;
        }

        public void setOrder(int order) {
            this.order = order;
        }
    }

    public record ResolvedService(String serviceId, ServiceType serviceType, String service, int order) {
    }

    public static class Toggle {
        private boolean enabled = true;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    private String normalizeService(String service) {
        if (isBlank(service)) {
            return "default";
        }
        return service.trim();
    }

    private boolean isServiceEnabled(ServiceType serviceType) {
        return switch (serviceType) {
            case MARIADB -> maria.isEnabled() && mariadb.isEnabled();
            case CLICKHOUSE -> clickhouse.isEnabled();
            case MONGODB -> mongodb.isEnabled();
            case KAFKA -> kafka.isEnabled();
        };
    }
}
