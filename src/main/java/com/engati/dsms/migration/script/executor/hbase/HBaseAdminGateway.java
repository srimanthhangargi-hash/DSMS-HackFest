package com.engati.dsms.migration.script.executor.hbase;

import java.util.List;

public interface HBaseAdminGateway {

    void createNamespace(String namespace);

    void dropNamespace(String namespace);

    void createTable(String table, List<String> columnFamilies);

    void disableTable(String table);

    void dropTable(String table);

    void runRaw(String command);
}
