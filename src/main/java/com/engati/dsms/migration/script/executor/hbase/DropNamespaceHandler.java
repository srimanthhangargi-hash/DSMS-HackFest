package com.engati.dsms.migration.script.executor.hbase;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(20)
public class DropNamespaceHandler implements HBaseCommandHandler {

    private final HBaseAdminGateway gateway;

    public DropNamespaceHandler(HBaseAdminGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean supports(HBaseCommand command) {
        return "drop_namespace".equals(command.verb());
    }

    @Override
    public void handle(HBaseCommand command) {
        if (command.args().size() != 1) {
            throw new IllegalArgumentException("drop_namespace requires exactly 1 argument");
        }
        gateway.dropNamespace(command.args().get(0));
    }
}
