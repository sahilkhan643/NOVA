package com.nova.config;

import com.nova.ai.service.AiQuotaInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.beans.factory.annotation.Value;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final String allowedOrigin;
    private final AiQuotaInterceptor aiQuota;

    public WebConfig(@Value("${nova.web.allowed-origin}") String allowedOrigin, AiQuotaInterceptor aiQuota) {
        this.allowedOrigin = allowedOrigin;
        this.aiQuota = aiQuota;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(aiQuota).addPathPatterns(
                "/api/v1/ai/advisor/**", "/api/v1/comparison/verdict",
                "/api/v1/products/*/review-insights", "/api/v1/orders/*/support",
                "/api/v1/budgets/**", "/api/v1/users/me/assistant/conversations/*/messages");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String loopbackAlias = loopbackAlias(allowedOrigin);
        String[] origins = loopbackAlias == null
                ? new String[]{allowedOrigin}
                : new String[]{allowedOrigin, loopbackAlias};
        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type", "Authorization", "Idempotency-Key", "X-Request-ID")
                .exposedHeaders("X-Request-ID")
                .maxAge(3600);
    }

    private String loopbackAlias(String origin) {
        try {
            URI uri = new URI(origin);
            String host = uri.getHost();
            String alias;
            if ("localhost".equalsIgnoreCase(host)) alias = "127.0.0.1";
            else if ("127.0.0.1".equals(host)) alias = "localhost";
            else return null;
            return new URI(uri.getScheme(), uri.getUserInfo(), alias, uri.getPort(), uri.getPath(),
                    uri.getQuery(), uri.getFragment()).toString();
        } catch (URISyntaxException | IllegalArgumentException invalidOrigin) {
            return null;
        }
    }
}
