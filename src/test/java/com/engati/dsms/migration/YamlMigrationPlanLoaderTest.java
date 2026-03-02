package com.engati.dsms.migration;

import com.engati.dsms.migration.loader.YamlMigrationPlanLoader;
import com.engati.dsms.migration.model.MigrationPlan;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class YamlMigrationPlanLoaderTest {

    @Test
    void loadsMigrationPlansFromClasspath() {
        YamlMigrationPlanLoader loader = new YamlMigrationPlanLoader();

        List<MigrationPlan> plans = loader.loadAll();

        assertThat(plans).isNotEmpty();
        assertThat(plans.get(0).id()).isEqualTo("001-bootstrap");
        assertThat(plans.get(0).changeSets()).isNotEmpty();
    }
}
