package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.model.ScriptFile;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;

@Component
public class SqlScriptExecutor implements ScriptExecutor {

    private static final Set<DatabaseKind> SUPPORTED = Set.of(
            DatabaseKind.MARIADB,
            DatabaseKind.MYSQL,
            DatabaseKind.POSTGRESQL,
            DatabaseKind.ORACLE,
            DatabaseKind.SQLSERVER,
            DatabaseKind.SQLITE
    );

    private final DataSource dataSource;

    public SqlScriptExecutor(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public boolean supports(DatabaseKind kind, ScriptFile scriptFile) {
        return SUPPORTED.contains(kind) && "sql".equals(scriptFile.extension());
    }

    @Override
    public void execute(ScriptFile scriptFile) {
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
