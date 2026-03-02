package com.engati.dsms.migration.script.executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
public class MongoDatabaseStartupLogger implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MongoDatabaseStartupLogger.class);

    private final MongoTemplate mongoTemplate;

    public MongoDatabaseStartupLogger(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Active Mongo database resolved by MongoTemplate: {}", mongoTemplate.getDb().getName());
    }
}
