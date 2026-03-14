package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MongoSchemaUpdateExecutor implements SchemaUpdateExecutor {

    private static final Logger log = LoggerFactory.getLogger(MongoSchemaUpdateExecutor.class);
    private static final Pattern USE_DB = Pattern.compile("^use\\s+(.+?);?$");
    private static final Pattern CREATE_COLLECTION = Pattern.compile("^db\\.createCollection\\((.+)\\);?$");
    private static final Pattern CREATE_INDEX = Pattern.compile("^db\\.([a-zA-Z0-9_]+)\\.createIndex\\((\\{.*})\\);?$");
    private static final Pattern RUN_COMMAND = Pattern.compile("^db\\.runCommand\\((\\{.*})\\);?$");

    private final MongoTemplate mongoTemplate;

    public MongoSchemaUpdateExecutor(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Set<ServiceType> supportedServiceTypes() {
        return Set.of(ServiceType.MONGODB);
    }

    @Override
    public boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile) {
        return kind == ServiceType.MONGODB && "js".equals(scriptFile.extension());
    }

    @Override
    public void execute(SchemaUpdateUnit scriptFile) {
        String defaultDb = mongoTemplate.getDb().getName();
        ExecutionContext context = new ExecutionContext(defaultDb);
        log.info("Executing Mongo script {} against database {}", scriptFile.path(), defaultDb);
        try {
            for (String rawLine : Files.readAllLines(scriptFile.path(), StandardCharsets.UTF_8)) {
                String line = rawLine.trim();
                if (line.isBlank() || line.startsWith("//") || line.startsWith("#")) {
                    continue;
                }
                executeLine(line, scriptFile, context);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read Mongo script: " + scriptFile.path(), ex);
        }
    }

    private void executeLine(String line, SchemaUpdateUnit scriptFile, ExecutionContext context) {
        Matcher useDb = USE_DB.matcher(line);
        if (useDb.matches()) {
            String selectedDb = unquote(useDb.group(1)).trim();
            if (selectedDb.isBlank()) {
                throw new IllegalArgumentException("Database name in `use` command cannot be empty: " + scriptFile.path());
            }
            context.currentDb = selectedDb;
            log.info("Mongo script {} switched to database {}", scriptFile.path(), selectedDb);
            return;
        }

        MongoDatabase database = mongoTemplate.getMongoDatabaseFactory().getMongoDatabase(context.currentDb);

        Matcher createCollection = CREATE_COLLECTION.matcher(line);
        if (createCollection.matches()) {
            String collection = unquote(createCollection.group(1));
            if (!collectionExists(database, collection)) {
                database.createCollection(collection);
            }
            return;
        }

        Matcher createIndex = CREATE_INDEX.matcher(line);
        if (createIndex.matches()) {
            String collection = createIndex.group(1);
            Document indexDoc = Document.parse(createIndex.group(2));
            database.getCollection(collection).createIndex(indexDoc, new IndexOptions());
            return;
        }

        Matcher runCommand = RUN_COMMAND.matcher(line);
        if (runCommand.matches()) {
            database.runCommand(Document.parse(runCommand.group(1)));
            return;
        }

        throw new IllegalArgumentException("Unsupported Mongo script line in " + scriptFile.path() + ": " + line);
    }

    private String unquote(String value) {
        String trimmed = value.trim();
        if ((trimmed.startsWith("\"") && trimmed.endsWith("\"")) || (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }

    private boolean collectionExists(MongoDatabase database, String collectionName) {
        for (String existing : database.listCollectionNames()) {
            if (existing.equals(collectionName)) {
                return true;
            }
        }
        return false;
    }

    private static class ExecutionContext {
        private String currentDb;

        private ExecutionContext(String currentDb) {
            this.currentDb = currentDb;
        }
    }
}
