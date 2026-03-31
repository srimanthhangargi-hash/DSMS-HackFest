package com.engati.dsms.migration.script.engine;

import com.engati.dsms.migration.model.ServiceType;

public interface SchemaUpdateLockProvider {

    boolean acquire(String targetId, ServiceType kind);

    void release(String targetId, ServiceType kind);
}
