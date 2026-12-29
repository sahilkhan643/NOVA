package com.nova.config;

import com.nova.auth.repository.RevokedAccessTokenRepository;
import com.nova.auth.repository.UserAccountRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class JwtRevocationValidator implements OAuth2TokenValidator<Jwt> {
    private final RevokedAccessTokenRepository revokedTokens;
    private final UserAccountRepository users;

    public JwtRevocationValidator(RevokedAccessTokenRepository revokedTokens, UserAccountRepository users) {
        this.revokedTokens = revokedTokens;
        this.users = users;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String jti = token.getId();
        Long userId;
        Object rawVersion = token.getClaims().get("tokenVersion");
        Long tokenVersion = rawVersion instanceof Number number ? number.longValue() : null;
        try {
            userId = Long.parseLong(token.getSubject());
        } catch (RuntimeException invalidSubject) {
            userId = null;
        }
        Object rawRoles = token.getClaims().get("roles");
        if (jti == null || jti.isBlank() || userId == null || tokenVersion == null
                || !(rawRoles instanceof Collection<?> claims)
                || claims.stream().anyMatch(role -> !(role instanceof String))
                || revokedTokens.existsById(jti)) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Access token is revoked or account is inactive", null));
        }
        var user = users.findById(userId).orElse(null);
        Set<String> currentRoles = new HashSet<>();
        if (user != null) user.getRoles().forEach(role -> currentRoles.add(role.getName()));
        if (user == null || !"ACTIVE".equals(user.getStatus()) || user.getTokenVersion() != tokenVersion
                || !currentRoles.equals(new HashSet<>(claims))) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Access token is revoked or account is inactive", null));
        }
        return OAuth2TokenValidatorResult.success();
    }
}
