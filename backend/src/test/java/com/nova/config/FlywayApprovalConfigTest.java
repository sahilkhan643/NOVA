package com.nova.config;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class FlywayApprovalConfigTest {
    @Test
    void recognizesOnlyLoopbackPostgresUrls() {
        assertTrue(FlywayApprovalConfig.isLoopbackPostgres("jdbc:postgresql://127.0.0.1:5432/nova"));
        assertTrue(FlywayApprovalConfig.isLoopbackPostgres("jdbc:postgresql://localhost:5432/nova"));
        assertFalse(FlywayApprovalConfig.isLoopbackPostgres("jdbc:postgresql://localhost.example.com/nova"));
        assertFalse(FlywayApprovalConfig.isLoopbackPostgres(""));
    }

    @Test
    void remoteMigrationsRequireBothApprovalsEvenWithLocalDatasource() {
        var environment = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:postgresql://localhost/nova")
                .withProperty("spring.flyway.url", "jdbc:postgresql://database.example.test/nova");
        var customizer = new FlywayApprovalConfig().requireRemoteMigrationApproval(environment);
        var configuration = Flyway.configure();
        assertThrows(IllegalStateException.class, () -> customizer.customize(configuration));
        environment.setProperty("NOVA_CLOUD_SWITCH_APPROVED", "true");
        assertThrows(IllegalStateException.class, () -> customizer.customize(configuration));
        environment.setProperty("NOVA_CLOUD_FLYWAY_APPROVED", "true");
        assertDoesNotThrow(() -> customizer.customize(configuration));
    }
}
