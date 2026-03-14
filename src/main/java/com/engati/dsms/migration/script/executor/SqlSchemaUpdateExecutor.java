package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;

@Component
public class SqlSchemaUpdateExecutor implements SchemaUpdateExecutor {

    private static final Set<ServiceType> SUPPORTED = Set.of(
            ServiceType.MARIADB,
            ServiceType.CLICKHOUSE
    );

    private final DataSource dataSource;

    public SqlSchemaUpdateExecutor(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Set<ServiceType> supportedServiceTypes() {
        return SUPPORTED;
    }

    @Override
    public boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile) {
        return SUPPORTED.contains(kind) && "sql".equals(scriptFile.extension());
    }

    @Override
    public void execute(SchemaUpdateUnit scriptFile) {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(new FileSystemResource(scriptFile.path())), false, true,
                    ScriptUtils.DEFAULT_COMMENT_PREFIX, ScriptUtils.DEFAULT_STATEMENT_SEPARATOR,
                    ScriptUtils.DEFAULT_BLOCK_COMMENT_START_DELIMITER,
                    ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to execute SQL script: " + scriptFile.path(), ex);
        }
    }
}
