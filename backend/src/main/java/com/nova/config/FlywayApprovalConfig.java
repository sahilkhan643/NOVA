package com.nova.config;

import java.net.URI;
import java.util.Set;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** Protects remote databases even when Spring is started outside the launcher. */
@Configuration
public class FlywayApprovalConfig {
    @Bean
    FlywayConfigurationCustomizer requireRemoteMigrationApproval(Environment environment) {
        return configuration -> {
            String target = environment.getProperty("spring.flyway.url", "");
            if (target.isBlank()) target = environment.getProperty("spring.datasource.url", "");
            if (!isLoopbackPostgres(target)
                    && !(approved(environment, "NOVA_CLOUD_SWITCH_APPROVED")
                    && approved(environment, "NOVA_CLOUD_FLYWAY_APPROVED"))) {
                throw new IllegalStateException("Remote Flyway migrations require explicit cloud switch and migration approval");
            }
        };
    }

    private static boolean approved(Environment environment, String key) {
        return "true".equalsIgnoreCase(environment.getProperty(key, "false"));
    }

    static boolean isLoopbackPostgres(String url) {
        try {
            if (url == null || !url.startsWith("jdbc:postgresql://")) return false;
            URI uri = URI.create(url.substring("jdbc:".length()));
            return Set.of("localhost", "127.0.0.1", "::1", "[::1]").contains(uri.getHost());
        } catch (IllegalArgumentException | NullPointerException invalid) {
            return false;
        }
    }
}
