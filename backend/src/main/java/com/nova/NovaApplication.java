package com.nova;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import java.net.URI;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class NovaApplication {
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(NovaApplication.class);
        application.addInitializers(context -> enforceDatabaseSafety(context.getEnvironment()));
        application.run(args);
    }

    private static void enforceDatabaseSafety(ConfigurableEnvironment environment) {
        String mode = environment.getProperty("NOVA_DB_MODE", "local");
        String url = environment.getProperty("spring.datasource.url", "");
        URI postgresUri;
        try {
            String postgresUrl = url.startsWith("jdbc:") ? url.substring("jdbc:".length()) : url;
            postgresUri = URI.create(postgresUrl);
        } catch (IllegalArgumentException invalidUrl) {
            throw new IllegalStateException("Database URL is invalid; refusing to start NOVA.");
        }
        String host = postgresUri.getHost();
        if (host == null || !("postgres".equals(postgresUri.getScheme()) || "postgresql".equals(postgresUri.getScheme()))) {
            throw new IllegalStateException("Database URL must use PostgreSQL; refusing to start NOVA.");
        }
        host = host.replace("[", "").replace("]", "");
        boolean localHost = host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1") || host.equals("::1");
        if ("local".equalsIgnoreCase(mode)) {
            if (!localHost) throw new IllegalStateException("Remote database URL detected in local mode; refusing to connect.");
            return;
        }
        if (!"cloud".equalsIgnoreCase(mode) || localHost) {
            throw new IllegalStateException("Cloud database mode requires a remote PostgreSQL endpoint.");
        }
        if (!"true".equalsIgnoreCase(environment.getProperty("NOVA_CLOUD_SWITCH_APPROVED", "false"))) {
            throw new IllegalStateException("Cloud database startup is gated until NOVA_CLOUD_SWITCH_APPROVED=true.");
        }
        if (environment.getProperty("DB_URL", "").isBlank()
                || environment.getProperty("DB_USERNAME", "").isBlank()
                || environment.getProperty("DB_PASSWORD", "").isBlank()) {
            throw new IllegalStateException("Cloud database mode requires DB_URL, DB_USERNAME, and DB_PASSWORD.");
        }
        String normalizedUrl = url.toLowerCase(java.util.Locale.ROOT);
        if (!normalizedUrl.contains("sslmode=require") && !normalizedUrl.contains("sslmode=verify-full")) {
            throw new IllegalStateException("Cloud PostgreSQL must use TLS through sslmode=require or sslmode=verify-full.");
        }
        boolean flywayEnabled = environment.getProperty("spring.flyway.enabled", Boolean.class, true);
        if (flywayEnabled && !"true".equalsIgnoreCase(environment.getProperty("NOVA_CLOUD_FLYWAY_APPROVED", "false"))) {
            throw new IllegalStateException("Cloud Flyway startup is gated until NOVA_CLOUD_FLYWAY_APPROVED=true.");
        }
    }
}
