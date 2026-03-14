package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.SchemaUpdateChangeLogCollection;
import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import com.engati.dsms.migration.script.model.SchemaUpdateDirection;
import com.engati.dsms.migration.script.model.SchemaUpdateStatus;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Component
public class MongoSchemaUpdateChangeLogStore implements SchemaUpdateChangeLogStore {

    @Nullable
    private final MongoTemplate mongoTemplate;
    private final SchemaUpdateProperties properties;
    private final FileSchemaUpdateChangeLogStore fileStore;

    public MongoSchemaUpdateChangeLogStore(
            SchemaUpdateProperties properties,
            @Nullable MongoTemplate mongoTemplate
    ) {
        this.properties = properties;
        this.mongoTemplate = mongoTemplate;
        this.fileStore = new FileSchemaUpdateChangeLogStore(properties.getTempChangelogFile());
    }

    @Override
    public boolean isUpApplied(String targetId, ServiceType kind, String migrationId, String checksum) {
        if (properties.isUseTempFileChangelog()) {
            return fileStore.isUpApplied(targetId, kind, migrationId, checksum);
        }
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
    public void recordExecution(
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
        if (properties.isUseTempFileChangelog()) {
            fileStore.recordExecution(
                    targetId,
                    kind,
                    migrationId,
                    scriptId,
                    checksum,
                    scriptUser,
                    scriptIntent,
                    direction,
                    status
            );
            return;
        }
        String collection = collection(kind);
        Document doc = new Document();
        doc.put("serviceId", targetId);
        doc.put("databaseKind", kind.name());
        doc.put("migrationId", migrationId);
        doc.put("scriptId", scriptId);
        doc.put("checksum", checksum);
        doc.put("scriptUser", scriptUser);
        doc.put("scriptIntent", scriptIntent);
        doc.put("direction", direction.name());
        doc.put("status", status.name());
        doc.put("executedAt", Instant.now().toString());
        mongoTemplate.getCollection(collection).insertOne(doc);
    }

    @Override
    public List<ScriptExecutionRecord> listRecords(String targetId, ServiceType kind) {
        if (properties.isUseTempFileChangelog()) {
            return fileStore.listRecords(targetId, kind);
        }
        String collection = collection(kind);
        Query query = new Query()
                .addCriteria(Criteria.where("serviceId").is(targetId).and("databaseKind").is(kind.name()))
                .with(Sort.by(Sort.Direction.ASC, "_id"));
        List<Document> docs = requireMongoTemplate().find(query, Document.class, collection);
        List<ScriptExecutionRecord> out = new ArrayList<>(docs.size());
        for (Document doc : docs) {
            out.add(new ScriptExecutionRecord(
                    doc.getString("serviceId"),
                    ServiceType.valueOf(doc.getString("databaseKind")),
                    doc.getString("migrationId"),
                    doc.getString("scriptId"),
                    doc.getString("checksum"),
                    doc.getString("scriptUser"),
                    doc.getString("scriptIntent"),
                    SchemaUpdateDirection.valueOf(doc.getString("direction")),
                    SchemaUpdateStatus.valueOf(doc.getString("status")),
                    doc.getString("executedAt")
            ));
        }
        return out;
    }

    private String collection(ServiceType kind) {
        return SchemaUpdateChangeLogCollection.forDatabase(kind).collectionName();
    }

    private MongoTemplate requireMongoTemplate() {
        if (mongoTemplate == null) {
            throw new IllegalStateException(
                    "MongoTemplate is required for changelog store unless dsms.schema-update.use-temp-file-changelog=true"
            );
        }
        return mongoTemplate;
    }
}
