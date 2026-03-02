package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.DatabaseKind;
import com.engati.dsms.migration.script.model.ScriptFile;

public interface ScriptExecutor {

    boolean supports(DatabaseKind kind, ScriptFile scriptFile);

    void execute(ScriptFile scriptFile);
}
