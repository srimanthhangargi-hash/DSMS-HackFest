package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.executor.hbase.HBaseCommand;
import com.engati.dsms.migration.script.executor.hbase.HBaseCommandHandler;
import com.engati.dsms.migration.script.executor.hbase.HBaseCommandParser;
import com.engati.dsms.migration.script.model.ScriptFile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

@Component
public class HBaseScriptExecutor implements ScriptExecutor {

    private final List<HBaseCommandHandler> handlers;

    public HBaseScriptExecutor(List<HBaseCommandHandler> handlers) {
        this.handlers = List.copyOf(handlers);
    }

    @Override
    public boolean supports(DatabaseKind kind, ScriptFile scriptFile) {
        return kind == DatabaseKind.HBASE && "hbase".equals(scriptFile.extension());
    }

    @Override
    public void execute(ScriptFile scriptFile) {
        try {
            List<String> lines = Files.readAllLines(scriptFile.path(), StandardCharsets.UTF_8);
            for (int lineNumber = 1; lineNumber <= lines.size(); lineNumber++) {
                String line = lines.get(lineNumber - 1).trim();
                if (line.isBlank() || line.startsWith("#") || line.startsWith("//")) {
                    continue;
                }

                HBaseCommand command = HBaseCommandParser.parse(line);
                HBaseCommandHandler handler = findHandler(command, scriptFile, lineNumber);
                handler.handle(command);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read HBase script: " + scriptFile.path(), ex);
        }
    }

    private HBaseCommandHandler findHandler(HBaseCommand command, ScriptFile scriptFile, int lineNumber) {
        return handlers.stream()
                .filter(handler -> handler.supports(command))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No HBase handler for command '" + command.verb() + "' at "
                                + scriptFile.path() + ":" + lineNumber));
    }
}
