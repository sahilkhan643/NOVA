package com.nova.assistant;

import java.net.URI;
import java.util.Set;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration
public class AssistantPreviewGuard {
    @Bean
    static BeanFactoryPostProcessor requireIsolatedAssistantPreview(Environment env) {
        return factory -> {
            boolean enabled = env.getProperty("nova.assistant.enabled", Boolean.class, false);
            boolean preview = env.acceptsProfiles(Profiles.of("assistant-preview"));
            if (!enabled && !preview) return;
            String url = env.getProperty("spring.datasource.url", "");
            boolean isolated = "true".equalsIgnoreCase(env.getProperty("NOVA_ASSISTANT_ISOLATED", "false"));
            boolean validTarget = false;
            try {
                if (url.startsWith("jdbc:postgresql://")) {
                    URI uri = URI.create(url.substring(5));
                    validTarget = Set.of("localhost","127.0.0.1","[::1]","::1").contains(uri.getHost())
                            && uri.getPath() != null && uri.getPath().matches("/nova_assistant_[a-zA-Z0-9_]+");
                }
            } catch (IllegalArgumentException ignored) { }
            String flywayUrl = env.getProperty("spring.flyway.url", "");
            if (!flywayUrl.isBlank() && !flywayUrl.equals(url)) validTarget = false;
            if (url.matches(".*?/nova_test") && "true".equalsIgnoreCase(env.getProperty("NOVA_ISOLATED_TEST_DATABASE", "false"))) {
                try {
                    URI uri = URI.create(url.substring(5));
                    validTarget = Set.of("localhost","127.0.0.1","[::1]","::1").contains(uri.getHost())
                            && "/nova_test".equals(uri.getPath()) && (flywayUrl.isBlank() || flywayUrl.equals(url));
                } catch (IllegalArgumentException ignored) { validTarget = false; }
            }
            if (env.getProperty("NOVA_AI_INTERNAL_TOKEN", "").length() < 32) {
                throw new IllegalStateException("Assistant preview requires a private internal AI token");
            }
            if (!isolated || !preview || !validTarget || env.acceptsProfiles(Profiles.of("cloud"))
                    || !env.getProperty("spring.flyway.enabled", Boolean.class, false)) {
                throw new IllegalStateException("Assistant preview requires an isolated loopback nova_assistant_* database, preview profile and explicit Flyway enablement");
            }
        };
    }
}
