package com.nova.integration;

import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.service.AuthService;
import com.nova.support.IsolatedDatabaseSupport;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named = "NOVA_ISOLATED_TEST_DATABASE", matches = "true")
class SecurityWorkflowIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired AuthService auth;
    @Autowired JwtEncoder encoder;
    @Autowired MockMvc mvc;

    @Test
    void refreshRotationLogoutAndRoleBoundaries() throws Exception {
        var session = auth.register(new RegisterRequest("security-" + UUID.randomUUID() + "@example.test",
                "Isolated-Test-Password-492!", "Security test", null)).session();
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + session.accessToken()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/products").header("Authorization", "Bearer " + session.accessToken()))
                .andExpect(status().isForbidden());

        var rotated = auth.refresh(session.refreshToken());
        assertNotEquals(session.refreshToken(), rotated.refreshToken());
        mvc.perform(post("/api/v1/auth/refresh").contentType(APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + session.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + rotated.accessToken())
                        .contentType(APPLICATION_JSON).content("{\"refreshToken\":\"" + rotated.refreshToken() + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + rotated.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredOrElevatedClaimsAreRejected() throws Exception {
        var session = auth.register(new RegisterRequest("claims-" + UUID.randomUUID() + "@example.test",
                "Isolated-Test-Password-492!", "Claims test", null)).session();
        Instant now = Instant.now();
        for (boolean expired : List.of(true, false)) {
            var claims = JwtClaimsSet.builder().issuer("nova").subject(session.user().id().toString())
                    .id(UUID.randomUUID().toString()).issuedAt(now.minusSeconds(600))
                    .expiresAt(expired ? now.minusSeconds(120) : now.plusSeconds(300))
                    .claim("tokenVersion", 0L).claim("roles", List.of(expired ? "CUSTOMER" : "ADMIN")).build();
            String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
            mvc.perform(get("/api/v1/admin/products").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }
    }
}
