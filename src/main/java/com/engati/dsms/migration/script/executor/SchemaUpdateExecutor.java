package com.engati.dsms.migration.script.executor;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.model.SchemaUpdateUnit;

import java.util.Set;

public interface SchemaUpdateExecutor {

    Set<ServiceType> supportedServiceTypes();

    boolean supports(ServiceType kind, SchemaUpdateUnit scriptFile);

    void execute(SchemaUpdateUnit scriptFile);
}
