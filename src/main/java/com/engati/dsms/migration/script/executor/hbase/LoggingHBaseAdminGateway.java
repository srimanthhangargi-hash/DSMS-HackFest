package com.engati.dsms.migration.script.executor.hbase;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(prefix = "dsms.hbase.gateway", name = "enabled", havingValue = "false", matchIfMissing = true)
public class LoggingHBaseAdminGateway implements HBaseAdminGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingHBaseAdminGateway.class);

    @Override
    public void createNamespace(String namespace) {
        log.info("HBase create_namespace '{}'", namespace);
    }

    @Override
    public void dropNamespace(String namespace) {
        log.info("HBase drop_namespace '{}'", namespace);
    }

    @Override
    public void createTable(String table, List<String> columnFamilies) {
        log.info("HBase create table='{}' cfs={}", table, columnFamilies);
    }

    @Override
    public void disableTable(String table) {
        log.info("HBase disable table='{}'", table);
    }

    @Override
    public void dropTable(String table) {
        log.info("HBase drop table='{}'", table);
    }

    @Override
    public void runRaw(String command) {
        log.info("HBase raw command: {}", command);
    }
}
