package com.engati.dsms.migration.script.store;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.model.ScriptExecutionDirection;
import com.engati.dsms.migration.script.model.ScriptExecutionStatus;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

class MongoScriptChangeLogStore implements ScriptChangeLogStore {

    private static final String COLLECTION = "dsms_script_changelog";
    private final MongoTemplate mongoTemplate;

    MongoScriptChangeLogStore(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public boolean isUpApplied(String targetId, DatabaseKind kind, String migrationId, String checksum) {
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
    public void recordExecution(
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
        Document doc = new Document();
        doc.put("targetId", targetId);
        doc.put("databaseKind", kind.name());
        doc.put("migrationId", migrationId);
        doc.put("scriptId", scriptId);
        doc.put("checksum", checksum);
        doc.put("scriptUser", scriptUser);
        doc.put("scriptIntent", scriptIntent);
        doc.put("direction", direction.name());
        doc.put("status", status.name());
        doc.put("executedAt", Instant.now().toString());
        mongoTemplate.getCollection(COLLECTION).insertOne(doc);
    }

    @Override
    public List<ScriptExecutionRecord> listRecords(String targetId, DatabaseKind kind) {
        Query query = new Query()
                .addCriteria(Criteria.where("targetId").is(targetId).and("databaseKind").is(kind.name()))
                .with(Sort.by(Sort.Direction.ASC, "_id"));
        List<Document> docs = mongoTemplate.find(query, Document.class, COLLECTION);
        List<ScriptExecutionRecord> out = new ArrayList<>(docs.size());
        for (Document doc : docs) {
            out.add(new ScriptExecutionRecord(
                    doc.getString("targetId"),
                    DatabaseKind.valueOf(doc.getString("databaseKind")),
                    doc.getString("migrationId"),
                    doc.getString("scriptId"),
                    doc.getString("checksum"),
                    doc.getString("scriptUser"),
                    doc.getString("scriptIntent"),
                    ScriptExecutionDirection.valueOf(doc.getString("direction")),
                    ScriptExecutionStatus.valueOf(doc.getString("status")),
                    doc.getString("executedAt")
            ));
        }
        return out;
    }
}
