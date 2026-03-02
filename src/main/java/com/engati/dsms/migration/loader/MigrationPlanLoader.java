package com.engati.dsms.migration.loader;

import com.engati.dsms.migration.model.MigrationPlan;

import java.util.List;

public interface MigrationPlanLoader {
    List<MigrationPlan> loadAll();
}
