package com.engati.dsms.migration.script.executor.hbase;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.NamespaceDescriptor;
import org.apache.hadoop.hbase.NamespaceExistException;
import org.apache.hadoop.hbase.NamespaceNotFoundException;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Admin;
import org.apache.hadoop.hbase.client.ColumnFamilyDescriptor;
import org.apache.hadoop.hbase.client.ColumnFamilyDescriptorBuilder;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.TableDescriptorBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
@ConditionalOnProperty(prefix = "dsms.hbase.gateway", name = "enabled", havingValue = "true")
public class ClientHBaseAdminGateway implements HBaseAdminGateway, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(ClientHBaseAdminGateway.class);

    private final HBaseGatewayProperties properties;
    private volatile Connection connection;
    private volatile Admin admin;

    public ClientHBaseAdminGateway(HBaseGatewayProperties properties) {
        this.properties = properties;
    }

    @Override
    public void createNamespace(String namespace) {
        withAdmin(a -> {
            try {
                a.getNamespaceDescriptor(namespace);
                log.info("HBase namespace already exists: {}", namespace);
            } catch (NamespaceNotFoundException ex) {
                a.createNamespace(NamespaceDescriptor.create(namespace).build());
                log.info("HBase namespace created: {}", namespace);
            }
        });
    }

    @Override
    public void dropNamespace(String namespace) {
        withAdmin(a -> {
            try {
                a.deleteNamespace(namespace);
                log.info("HBase namespace dropped: {}", namespace);
            } catch (NamespaceNotFoundException ex) {
                log.info("HBase namespace not found, skip drop: {}", namespace);
            }
        });
    }

    @Override
    public void createTable(String table, List<String> columnFamilies) {
        withAdmin(a -> {
            TableName tableName = TableName.valueOf(table);
            if (a.tableExists(tableName)) {
                log.info("HBase table already exists: {}", table);
                return;
            }

            TableDescriptorBuilder builder = TableDescriptorBuilder.newBuilder(tableName);
            for (String family : columnFamilies) {
                ColumnFamilyDescriptor cfd = ColumnFamilyDescriptorBuilder
                        .newBuilder(family.getBytes(StandardCharsets.UTF_8))
                        .build();
                builder.setColumnFamily(cfd);
            }
            a.createTable(builder.build());
            log.info("HBase table created: {} with cfs={}", table, columnFamilies);
        });
    }

    @Override
    public void disableTable(String table) {
        withAdmin(a -> {
            TableName tableName = TableName.valueOf(table);
            if (!a.tableExists(tableName)) {
                log.info("HBase table not found, skip disable: {}", table);
                return;
            }
            if (!a.isTableDisabled(tableName)) {
                a.disableTable(tableName);
                log.info("HBase table disabled: {}", table);
            }
        });
    }

    @Override
    public void dropTable(String table) {
        withAdmin(a -> {
            TableName tableName = TableName.valueOf(table);
            if (!a.tableExists(tableName)) {
                log.info("HBase table not found, skip drop: {}", table);
                return;
            }
            if (!a.isTableDisabled(tableName)) {
                a.disableTable(tableName);
            }
            a.deleteTable(tableName);
            log.info("HBase table dropped: {}", table);
        });
    }

    @Override
    public void runRaw(String command) {
        throw new UnsupportedOperationException("Raw HBase shell command is not supported by Admin API: " + command);
    }

    private void withAdmin(AdminConsumer consumer) {
        try {
            consumer.accept(admin());
        } catch (NamespaceExistException ex) {
            log.info("HBase namespace already exists, skip: {}", ex.getMessage());
        } catch (IOException ex) {
            throw new IllegalStateException("HBase admin operation failed", ex);
        }
    }

    private Admin admin() throws IOException {
        Admin localAdmin = admin;
        if (localAdmin != null) {
            return localAdmin;
        }

        synchronized (this) {
            if (admin == null) {
                Connection conn = ConnectionFactory.createConnection(configuration());
                Admin createdAdmin = conn.getAdmin();
                this.connection = conn;
                this.admin = createdAdmin;
            }
            return admin;
        }
    }

    private Configuration configuration() {
        Configuration conf = HBaseConfiguration.create();
        conf.set("hbase.zookeeper.quorum", properties.getZookeeperQuorum());
        conf.setInt("hbase.zookeeper.property.clientPort", properties.getZookeeperClientPort());
        conf.set("zookeeper.znode.parent", properties.getZnodeParent());
        conf.setInt("hbase.rpc.timeout", properties.getRpcTimeoutMs());
        conf.setInt("hbase.client.operation.timeout", properties.getOperationTimeoutMs());
        if (properties.getMaster() != null && !properties.getMaster().isBlank()) {
            conf.set("hbase.master", properties.getMaster());
        }
        return conf;
    }

    @FunctionalInterface
    private interface AdminConsumer {
        void accept(Admin admin) throws IOException;
    }

    @Override
    public void destroy() throws Exception {
        if (admin != null) {
            admin.close();
        }
        if (connection != null) {
            connection.close();
        }
    }
}
