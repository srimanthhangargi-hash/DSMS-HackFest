package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.KafkaSchemaUpdateProperties;
import com.engati.dsms.migration.script.model.SchemaUpdateDirection;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.CreatePartitionsResult;
import org.apache.kafka.common.KafkaFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KafkaSchemaUpdateExecutorTest {

    @TempDir
    Path tempDir;

    @Test
    void supportsKafkaFilesOnly() {
        KafkaSchemaUpdateProperties properties = new KafkaSchemaUpdateProperties();
        KafkaSchemaUpdateExecutor executor = new KafkaSchemaUpdateExecutor(properties);

        SchemaUpdateUnit kafkaScript = new SchemaUpdateUnit(
                "kafka/V001__topic_partitions",
                "kafka/V001__topic_partitions.up.kafka",
                Path.of("kafka/V001__topic_partitions.up.kafka"),
                "checksum",
                "kafka",
                SchemaUpdateDirection.UP,
                null
        );

        assertThat(executor.supports(ServiceType.KAFKA, kafkaScript)).isTrue();
        assertThat(executor.supports(ServiceType.MARIADB, kafkaScript)).isFalse();
    }

    @Test
    void executesAlterPartitionsLine() throws Exception {
        Path script = tempDir.resolve("V001__topic_partitions.up.kafka");
        Files.writeString(script, "ALTER_PARTITIONS topic=orders partitions=12;\n");

        KafkaSchemaUpdateProperties properties = new KafkaSchemaUpdateProperties();
        properties.setBootstrapServers("localhost:9092");

        Admin admin = mock(Admin.class);
        CreatePartitionsResult result = mock(CreatePartitionsResult.class);
        when(admin.createPartitions(anyMap())).thenReturn(result);
        when(result.all()).thenReturn(KafkaFuture.completedFuture(null));

        Function<java.util.Properties, Admin> adminFactory = ignored -> admin;
        KafkaSchemaUpdateExecutor executor = new KafkaSchemaUpdateExecutor(properties, adminFactory);

        SchemaUpdateUnit unit = new SchemaUpdateUnit(
                "kafka/V001__topic_partitions",
                "kafka/V001__topic_partitions.up.kafka",
                script,
                "checksum",
                "kafka",
                SchemaUpdateDirection.UP,
                null
        );

        executor.execute(unit);

        verify(admin, times(1)).createPartitions(anyMap());
        verify(result, times(1)).all();
        verify(admin, times(1)).close();
    }
}
