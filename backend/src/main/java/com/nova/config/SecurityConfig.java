package com.nova.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nova.auth.repository.RevokedAccessTokenRepository;
import com.nova.auth.repository.UserAccountRepository;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import jakarta.servlet.DispatcherType;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    private final SecretKey signingKey;

    private final String imageCspOrigins;

    public SecurityConfig(@Value("${nova.security.jwt-secret}") String secret,
                          @Value("${nova.images.r2.public-base-url:}") String r2PublicBaseUrl,
                          Environment environment) {
        boolean local = environment.acceptsProfiles(Profiles.of("local"))
                && !environment.acceptsProfiles(Profiles.of("cloud"))
                && "local".equalsIgnoreCase(environment.getProperty("NOVA_DB_MODE", "local"));
        this.signingKey = JwtSigningKey.create(secret, local);
        this.imageCspOrigins = imageOrigin(r2PublicBaseUrl);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtDecoder jwtDecoder(RevokedAccessTokenRepository revokedTokens, UserAccountRepository users) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer("nova"), new JwtRevocationValidator(revokedTokens, users)));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
        authenticationConverter.setJwtGrantedAuthoritiesConverter(authorities);

        return http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(policy -> policy.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; img-src 'self' data: https://res.cloudinary.com" + imageCspOrigins + "; style-src 'self' 'unsafe-inline'; script-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'")))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/media/public/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/media/public/products/*").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/v3/api-docs", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/v1/health", "/api/v1/health/ready", "/api/v1/auth/**", "/api/v1/categories", "/api/v1/brands", "/api/v1/ai/advisor/**", "/api/v1/comparison/verdict", "/api/v1/storefront/campaigns", "/api/v1/assistant/capabilities").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/comparison/shares/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/comparison/shares").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/comparison/shares").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/comparison/shares/**").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/storefront/homepage", "/api/v1/storefront/sections/*/products").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/storefront/products/*/view").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products", "/api/v1/products/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews/*/images").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/products/*/reviews/*/helpful",
                                "/api/v1/products/*/reviews/*/reports").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/products/*/reviews/*/helpful").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/cart/**", "/api/v1/orders/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/wishlist/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/budgets/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/recommendations/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/rewards/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/referrals/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/price-alerts/**", "/api/v1/notifications/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/social/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/v1/admin/products/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/users/**").hasRole("CUSTOMER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.jwtAuthenticationConverter(authenticationConverter)))
                .build();
    }

    private String imageOrigin(String publicBaseUrl) {
        if (publicBaseUrl == null || publicBaseUrl.isBlank()) return "";
        try {
            URI uri = URI.create(publicBaseUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) return "";
            return " https://" + uri.getHost() + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
        } catch (IllegalArgumentException invalidBaseUrl) {
            return "";
        }
    }
}
