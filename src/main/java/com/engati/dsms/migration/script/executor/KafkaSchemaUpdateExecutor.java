package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.KafkaSchemaUpdateProperties;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewPartitions;
import org.apache.kafka.clients.admin.CreatePartitionsResult;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class KafkaSchemaUpdateExecutor implements SchemaUpdateExecutor {

    private static final Pattern ALTER_PARTITIONS = Pattern.compile(
            "^ALTER_PARTITIONS\\s+topic=([a-zA-Z0-9._-]+)\\s+partitions=(\\d+)\\s*;?$"
    );

    private final KafkaSchemaUpdateProperties properties;
    private final Function<Properties, Admin> adminFactory;

    @Autowired
    public KafkaSchemaUpdateExecutor(KafkaSchemaUpdateProperties properties) {
        this(properties, Admin::create);
    }

    KafkaSchemaUpdateExecutor(
            KafkaSchemaUpdateProperties properties,
            Function<Properties, Admin> adminFactory
    ) {
        this.properties = properties;
        this.adminFactory = adminFactory;
    }

    @Override
    public Set<ServiceType> supportedServiceTypes() {
        return Set.of(ServiceType.KAFKA);
    }

    @Override
    public boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile) {
        return kind == ServiceType.KAFKA && "kafka".equals(scriptFile.extension());
    }

    @Override
    public void execute(SchemaUpdateUnit scriptFile) {
        try {
            List<String> lines = Files.readAllLines(scriptFile.path(), StandardCharsets.UTF_8);
            try (Admin admin = adminFactory.apply(adminProperties())) {
                for (String rawLine : lines) {
                    String line = rawLine.trim();
                    if (line.isBlank() || line.startsWith("#") || line.startsWith("//")) {
                        continue;
                    }
                    executeLine(admin, line, scriptFile);
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read Kafka schema update: " + scriptFile.path(), ex);
        }
    }

    private void executeLine(Admin admin, String line, SchemaUpdateUnit scriptFile) {
        Matcher matcher = ALTER_PARTITIONS.matcher(line);
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    "Unsupported Kafka schema update line in " + scriptFile.path() + ": " + line
            );
        }

        String topic = matcher.group(1);
        int partitions = Integer.parseInt(matcher.group(2));
        if (partitions < 1) {
            throw new IllegalArgumentException(
                    "Kafka partitions must be >= 1 in " + scriptFile.path() + ": " + line
            );
        }

        try {
            Map<String, NewPartitions> request = Map.of(topic, NewPartitions.increaseTo(partitions));
            CreatePartitionsResult result = admin.createPartitions(request);
            result.all().get();
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Failed to update Kafka partitions for topic '" + topic + "' to " + partitions,
                    ex
            );
        }
    }

    private Properties adminProperties() {
        Properties props = new Properties();
        props.setProperty(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getBootstrapServers());
        return props;
    }
}
