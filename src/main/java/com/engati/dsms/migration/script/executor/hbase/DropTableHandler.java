package com.engati.dsms.migration.script.executor.hbase;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(50)
public class DropTableHandler implements HBaseCommandHandler {

    private final HBaseAdminGateway gateway;

    public DropTableHandler(HBaseAdminGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean supports(HBaseCommand command) {
        return "drop".equals(command.verb());
    }

    @Override
    public void handle(HBaseCommand command) {
        if (command.args().size() != 1) {
            throw new IllegalArgumentException("drop requires exactly 1 table argument");
        }
        gateway.dropTable(command.args().get(0));
    }
}
