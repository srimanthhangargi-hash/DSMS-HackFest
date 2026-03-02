package com.engati.dsms.migration.script.executor.hbase;

public interface HBaseCommandHandler {

    boolean supports(HBaseCommand command);

    void handle(HBaseCommand command);
}
