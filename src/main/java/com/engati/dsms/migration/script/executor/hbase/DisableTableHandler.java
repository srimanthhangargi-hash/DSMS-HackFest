package com.engati.dsms.migration.script.executor.hbase;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(40)
public class DisableTableHandler implements HBaseCommandHandler {

    private final HBaseAdminGateway gateway;

    public DisableTableHandler(HBaseAdminGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean supports(HBaseCommand command) {
        return "disable".equals(command.verb());
    }

    @Override
    public void handle(HBaseCommand command) {
        if (command.args().size() != 1) {
            throw new IllegalArgumentException("disable requires exactly 1 table argument");
        }
        gateway.disableTable(command.args().get(0));
    }
}
