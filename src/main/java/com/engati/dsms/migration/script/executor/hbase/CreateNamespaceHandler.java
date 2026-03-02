package com.engati.dsms.migration.script.executor.hbase;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(10)
public class CreateNamespaceHandler implements HBaseCommandHandler {

    private final HBaseAdminGateway gateway;

    public CreateNamespaceHandler(HBaseAdminGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean supports(HBaseCommand command) {
        return "create_namespace".equals(command.verb());
    }

    @Override
    public void handle(HBaseCommand command) {
        if (command.args().size() != 1) {
            throw new IllegalArgumentException("create_namespace requires exactly 1 argument");
        }
        gateway.createNamespace(command.args().get(0));
    }
}
