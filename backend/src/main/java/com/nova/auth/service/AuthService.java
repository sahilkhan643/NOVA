package com.nova.auth.service;

import com.nova.auth.dto.AuthResponse;
import com.nova.auth.dto.LoginRequest;
import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.dto.UserResponse;
import com.nova.auth.dto.RegistrationResponse;
import com.nova.auth.entity.Role;
import com.nova.auth.entity.RefreshToken;
import com.nova.auth.entity.UserAccount;
import com.nova.auth.entity.UserProfile;
import com.nova.auth.repository.RefreshTokenRepository;
import com.nova.auth.repository.RevokedAccessTokenRepository;
import com.nova.auth.entity.RevokedAccessToken;
import com.nova.auth.repository.RoleRepository;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.repository.UserProfileRepository;
import com.nova.rewards.service.ReferralService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserAccountRepository users;
    private final UserProfileRepository profiles;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokens;
    private final RevokedAccessTokenRepository revokedAccessTokens;
    private final LoginRateLimiter loginRateLimiter;
    private final AccountActionService accountActions;
    private final ReferralService referrals;
    private final boolean emailEnabled;
    private final long tokenMinutes;
    private final long refreshDays;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserAccountRepository users, UserProfileRepository profiles, RoleRepository roles, PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder, RefreshTokenRepository refreshTokens,
                       RevokedAccessTokenRepository revokedAccessTokens,
                       LoginRateLimiter loginRateLimiter,
                       AccountActionService accountActions, ReferralService referrals,
                       @Value("${nova.security.access-token-minutes}") long tokenMinutes,
                       @Value("${nova.security.refresh-token-days:30}") long refreshDays,
                       @Value("${nova.email.enabled:false}") boolean emailEnabled) {
        this.users = users;
        this.profiles = profiles;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokens = refreshTokens;
        this.revokedAccessTokens = revokedAccessTokens;
        this.loginRateLimiter = loginRateLimiter;
        this.accountActions = accountActions;
        this.referrals = referrals;
        this.emailEnabled = emailEnabled;
        this.tokenMinutes = Math.max(5, Math.min(tokenMinutes, 120));
        this.refreshDays = Math.max(1, Math.min(refreshDays, 90));
    }

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        Role customerRole = roles.findByName("CUSTOMER")
                .orElseThrow(() -> new IllegalStateException("CUSTOMER role is missing from the database"));
        UserAccount user = users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
                request.displayName().strip(), customerRole));
        profiles.save(new UserProfile(user));
        referrals.attachReferral(user, request.referralCode());
        if (emailEnabled) {
            user.requireEmailVerification();
            accountActions.sendVerification(user);
            return new RegistrationResponse(null, true, "Check your email to verify your account before signing in.");
        }
        user.recordSuccessfulLogin(Instant.now());
        return new RegistrationResponse(issue(user), false, "Your local NOVA account is ready.");
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String remoteAddress) {
        String email = normalizeEmail(request.email());
        loginRateLimiter.check(email, remoteAddress);
        UserAccount user = users.findByEmailIgnoreCase(email)
                .filter(candidate -> candidate.getStatus().equals("ACTIVE"))
                .filter(candidate -> !emailEnabled || candidate.isEmailVerified())
                .orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginRateLimiter.failed(email, remoteAddress);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect");
        }
        loginRateLimiter.succeeded(email, remoteAddress);
        user.recordSuccessfulLogin(Instant.now());
        return issue(user);
    }

    @Transactional
    public AuthResponse refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 200) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired");
        }
        String oldHash = hashToken(rawToken);
        RefreshToken previous = refreshTokens.findByTokenHashForUpdate(oldHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired"));
        Instant now = Instant.now();
        if (!previous.isUsableAt(now)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired");
        }
        UserAccount user = previous.getUser();
        if (!user.getStatus().equals("ACTIVE")) {
            previous.revoke(null);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is not active");
        }
        return issue(user, previous);
    }

    @Transactional
    public void logout(String rawToken, String accessJti, Instant accessExpiresAt) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 200) return;
        Instant now = Instant.now();
        refreshTokens.findByTokenHashForUpdate(hashToken(rawToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) token.revoke(null);
            token.getUser().recordLogout(now);
        });
        if (accessJti != null && accessJti.length() <= 64 && accessExpiresAt != null && accessExpiresAt.isAfter(now)
                && !revokedAccessTokens.existsById(accessJti)) {
            revokedAccessTokens.save(new RevokedAccessToken(accessJti, accessExpiresAt));
        }
        revokedAccessTokens.deleteByExpiresAtBefore(now);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String subject) {
        try {
            long id = Long.parseLong(subject);
            return users.findById(id).filter(user -> user.getStatus().equals("ACTIVE"))
                    .map(UserResponse::from)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is not active"));
        } catch (NumberFormatException error) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid access token");
        }
    }

    private AuthResponse issue(UserAccount user) { return issue(user, null); }

    private AuthResponse issue(UserAccount user, RefreshToken previous) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(tokenMinutes, ChronoUnit.MINUTES);
        Instant refreshExpiresAt = now.plus(refreshDays, ChronoUnit.DAYS);
        String jti = UUID.randomUUID().toString();
        byte[] randomBytes = new byte[48];
        random.nextBytes(randomBytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        String refreshHash = hashToken(refreshToken);
        if (previous != null) previous.revoke(refreshHash);
        refreshTokens.save(new RefreshToken(user, refreshHash, refreshExpiresAt));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(jti)
                .issuer("nova")
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(user.getId().toString())
                .claim("tokenVersion", user.getTokenVersion())
                .claim("email", user.getEmail())
                .claim("roles", user.getRoles().stream().map(Role::getName).toList())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        revokedAccessTokens.deleteByExpiresAtBefore(now);
        return new AuthResponse(token, "Bearer", ChronoUnit.SECONDS.between(now, expiresAt), expiresAt,
                refreshToken, ChronoUnit.SECONDS.between(now, refreshExpiresAt), UserResponse.from(user));
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
