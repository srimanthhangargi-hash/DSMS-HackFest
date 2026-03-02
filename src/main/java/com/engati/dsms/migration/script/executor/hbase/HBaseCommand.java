package com.engati.dsms.migration.script.executor.hbase;

import java.util.List;

public record HBaseCommand(
        String raw,
        String verb,
        List<String> args
) {
}
