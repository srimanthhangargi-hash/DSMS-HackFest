package com.engati.dsms.migration.script;

import com.engati.dsms.migration.model.ServiceType;
import com.engati.dsms.migration.script.config.SchemaUpdateProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaUpdatePropertiesTest {

    @Test
    void resolvesTargetsByOrderAndServiceFilter() {
        SchemaUpdateProperties properties = new SchemaUpdateProperties();

        SchemaUpdateProperties.TargetConfig billing = new SchemaUpdateProperties.TargetConfig();
        billing.setTargetId("prod-billing");
        billing.setDatabaseKind(ServiceType.MARIADB);
        billing.setService("billing");
        billing.setOrder(20);

        SchemaUpdateProperties.TargetConfig crm = new SchemaUpdateProperties.TargetConfig();
        crm.setTargetId("prod-crm");
        crm.setDatabaseKind(ServiceType.MONGODB);
        crm.setService("crm");
        crm.setOrder(10);

        SchemaUpdateProperties.TargetConfig billingReplica = new SchemaUpdateProperties.TargetConfig();
        billingReplica.setTargetId("prod-billing-replica");
        billingReplica.setDatabaseKind(ServiceType.MARIADB);
        billingReplica.setService("billing");
        billingReplica.setOrder(5);

        properties.setTargets(List.of(billing, crm, billingReplica));
        properties.setIncludeServices(List.of("billing"));

        List<SchemaUpdateProperties.ResolvedService> resolved = properties.resolvedTargets();

        assertThat(resolved).hasSize(2);
        assertThat(resolved.get(0).serviceId()).isEqualTo("prod-billing-replica");
        assertThat(resolved.get(1).serviceId()).isEqualTo("prod-billing");
        assertThat(resolved.get(0).service()).isEqualTo("billing");
        assertThat(resolved.get(1).service()).isEqualTo("billing");
    }

    @Test
    void skipsTargetsWhenDatabaseToggleDisabled() {
        SchemaUpdateProperties properties = new SchemaUpdateProperties();

        SchemaUpdateProperties.TargetConfig maria = new SchemaUpdateProperties.TargetConfig();
        maria.setTargetId("local-maria");
        maria.setDatabaseKind(ServiceType.MARIADB);

        SchemaUpdateProperties.TargetConfig mongo = new SchemaUpdateProperties.TargetConfig();
        mongo.setTargetId("local-mongo");
        mongo.setDatabaseKind(ServiceType.MONGODB);

        properties.setTargets(List.of(maria, mongo));

        SchemaUpdateProperties.Toggle mariaToggle = new SchemaUpdateProperties.Toggle();
        mariaToggle.setEnabled(false);
        properties.setMaria(mariaToggle);

        List<SchemaUpdateProperties.ResolvedService> resolved = properties.resolvedTargets();
        assertThat(resolved).hasSize(1);
        assertThat(resolved.get(0).serviceType()).isEqualTo(ServiceType.MONGODB);
    }
}
