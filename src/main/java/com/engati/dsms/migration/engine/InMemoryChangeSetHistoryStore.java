package com.engati.dsms.migration.engine;

import com.engati.dsms.migration.model.MigrationTarget;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryChangeSetHistoryStore implements ChangeSetHistoryStore {

    private final Set<String> appliedKeys = ConcurrentHashMap.newKeySet();

    @Override
    public boolean wasApplied(MigrationTarget target, String changeSetId) {
        return appliedKeys.contains(key(target, changeSetId));
    }

    @Override
    public void markApplied(MigrationTarget target, String changeSetId) {
        appliedKeys.add(key(target, changeSetId));
    }

    private String key(MigrationTarget target, String changeSetId) {
        return target.targetId() + "::" + target.databaseKind() + "::" + changeSetId;
    }
}
