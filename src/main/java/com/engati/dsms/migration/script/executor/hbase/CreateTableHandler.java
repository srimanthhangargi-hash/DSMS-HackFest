package com.engati.dsms.migration.script.executor.hbase;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(30)
public class CreateTableHandler implements HBaseCommandHandler {

    private final HBaseAdminGateway gateway;

    public CreateTableHandler(HBaseAdminGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean supports(HBaseCommand command) {
        return "create".equals(command.verb());
    }

    @Override
    public void handle(HBaseCommand command) {
        if (command.args().size() < 2) {
            throw new IllegalArgumentException("create requires table + at least one column family");
        }

        String table = command.args().get(0);
        List<String> families = command.args().subList(1, command.args().size());
        gateway.createTable(table, families);
    }
}
