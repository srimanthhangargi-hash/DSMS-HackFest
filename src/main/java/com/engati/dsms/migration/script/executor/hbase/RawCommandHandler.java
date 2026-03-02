package com.engati.dsms.migration.script.executor.hbase;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1000)
public class RawCommandHandler implements HBaseCommandHandler {

    private final HBaseAdminGateway gateway;

    public RawCommandHandler(HBaseAdminGateway gateway) {
        this.gateway = gateway;
    }

    @Override
    public boolean supports(HBaseCommand command) {
        return true;
    }

    @Override
    public void handle(HBaseCommand command) {
        gateway.runRaw(command.raw());
    }
}
