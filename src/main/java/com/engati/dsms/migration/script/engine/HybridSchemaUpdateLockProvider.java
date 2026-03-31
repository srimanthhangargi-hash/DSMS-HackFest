package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import org.bson.Document;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class HybridSchemaUpdateLockProvider implements SchemaUpdateLockProvider {

    private static final String MONGO_COLLECTION = "dsms_script_migration_lock";
    private static final ConcurrentHashMap<String, String> TEMP_LOCKS = new ConcurrentHashMap<>();

    private final SchemaUpdateProperties properties;
    @Nullable
    private final org.springframework.data.mongodb.core.MongoTemplate mongoTemplate;
    private final String ownerId = ownerId();

    public HybridSchemaUpdateLockProvider(
            SchemaUpdateProperties properties,
            @Nullable org.springframework.data.mongodb.core.MongoTemplate mongoTemplate
    ) {
        this.properties = properties;
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public boolean acquire(String targetId, ServiceType kind) {
        if (!properties.isLockEnabled()) {
            return true;
        }
        if (properties.isUseTempFileChangelog()) {
            return acquireTemp(lockKey(targetId, kind));
        }
        return acquireMongo(lockKey(targetId, kind));
    }

    @Override
    public void release(String targetId, ServiceType kind) {
        if (!properties.isLockEnabled()) {
            return;
        }
        if (properties.isUseTempFileChangelog()) {
            releaseTemp(lockKey(targetId, kind));
            return;
        }
        releaseMongo(lockKey(targetId, kind));
    }

    private boolean acquireTemp(String lockKey) {
        return TEMP_LOCKS.putIfAbsent(lockKey, ownerId) == null;
    }

    private void releaseTemp(String lockKey) {
        TEMP_LOCKS.computeIfPresent(lockKey, (key, value) -> value.equals(ownerId) ? null : value);
    }

    private boolean acquireMongo(String lockKey) {
        org.springframework.data.mongodb.core.MongoTemplate template = requireMongoTemplate();
        try {
            Document lockDoc = new Document("_id", lockKey)
                    .append("ownerId", ownerId)
                    .append("acquiredAt", Instant.now().toString());
            template.getCollection(MONGO_COLLECTION).insertOne(lockDoc);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private void releaseMongo(String lockKey) {
        requireMongoTemplate().getCollection(MONGO_COLLECTION)
                .deleteOne(new Document("_id", lockKey).append("ownerId", ownerId));
    }

    private org.springframework.data.mongodb.core.MongoTemplate requireMongoTemplate() {
        if (mongoTemplate == null) {
            throw new IllegalStateException(
                    "MongoTemplate is required for migration lock. Configure spring.data.mongodb.uri."
            );
        }
        return mongoTemplate;
    }

    private String lockKey(String targetId, ServiceType kind) {
        return targetId + ":" + kind.name();
    }

    private String ownerId() {
        String host = "unknown-host";
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ignored) {
        }
        String jvm = ManagementFactory.getRuntimeMXBean().getName();
        return host + ":" + jvm;
    }
}
