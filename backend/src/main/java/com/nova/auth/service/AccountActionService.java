package com.nova.auth.service;

import com.nova.auth.entity.AccountActionToken;
import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.AccountActionTokenRepository;
import com.nova.auth.repository.RefreshTokenRepository;
import com.nova.auth.repository.UserAccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class AccountActionService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String VERIFY_EMAIL = "VERIFY_EMAIL";
    private static final String PASSWORD_RESET = "PASSWORD_RESET";

    private final AccountActionTokenRepository tokens;
    private final UserAccountRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwords;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final boolean enabled;
    private final String from;
    private final String frontendOrigin;

    public AccountActionService(AccountActionTokenRepository tokens, UserAccountRepository users,
                                RefreshTokenRepository refreshTokens, PasswordEncoder passwords,
                                ObjectProvider<JavaMailSender> mailSenders,
                                @Value("${nova.email.enabled:false}") boolean enabled,
                                @Value("${nova.email.from:nova@localhost}") String from,
                                @Value("${nova.email.frontend-origin:http://localhost:4200}") String frontendOrigin) {
        this.tokens = tokens;
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwords = passwords;
        this.mailSenders = mailSenders;
        this.enabled = enabled;
        this.from = from;
        this.frontendOrigin = frontendOrigin.replaceAll("/+$", "");
    }

    public boolean isEnabled() { return enabled; }

    public void sendVerification(UserAccount user) {
        if (enabled) sendToken(user, VERIFY_EMAIL, ChronoUnit.HOURS, 24,
                "Verify your NOVA email", "verifyEmail");
    }

    public void requestVerification(String email) {
        if (!enabled) return;
        users.findByEmailIgnoreCase(normalizeEmail(email))
                .filter(user -> "ACTIVE".equals(user.getStatus()) && !user.isEmailVerified())
                .ifPresent(this::sendVerification);
    }

    public void confirmVerification(String rawToken) {
        AccountActionToken token = findUsable(rawToken, VERIFY_EMAIL);
        token.consume(Instant.now());
        token.getUser().verifyEmail();
    }

    public void requestPasswordReset(String email) {
        if (!enabled) return;
        users.findByEmailIgnoreCase(normalizeEmail(email))
                .filter(user -> "ACTIVE".equals(user.getStatus()))
                .ifPresent(user -> sendToken(user, PASSWORD_RESET, ChronoUnit.MINUTES, 30,
                        "Reset your NOVA password", "resetPassword"));
    }

    public void resetPassword(String rawToken, String newPassword) {
        AccountActionToken token = findUsable(rawToken, PASSWORD_RESET);
        Instant now = Instant.now();
        UserAccount user = token.getUser();
        token.consume(now);
        user.changePassword(passwords.encode(newPassword));
        refreshTokens.revokeAllForUser(user.getId());
    }

    private void sendToken(UserAccount user, String purpose, ChronoUnit unit, long expiry,
                           String subject, String queryParameter) {
        tokens.deleteByExpiresAtBefore(Instant.now());
        tokens.deleteByUser_IdAndPurposeAndConsumedAtIsNull(user.getId(), purpose);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new AccountActionToken(user, hash(raw), purpose, Instant.now().plus(expiry, unit)));
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (sender == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email delivery is not configured");
        String url = frontendOrigin + "/?" + queryParameter + "=" + raw;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject(subject);
        message.setText("Use this one-time NOVA link before it expires:\n\n" + url
                + "\n\nIf you did not request this, you can ignore this email.");
        try {
            sender.send(message);
        } catch (RuntimeException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email delivery could not be completed");
        }
    }

    private AccountActionToken findUsable(String rawToken, String purpose) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email actions are not enabled");
        if (rawToken == null || rawToken.length() < 32 || rawToken.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The link is invalid or expired");
        }
        return tokens.findByHashAndPurposeForUpdate(hash(rawToken), purpose)
                .filter(item -> item.isUsableAt(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "The link is invalid or expired"));
    }

    private String normalizeEmail(String email) { return email.strip().toLowerCase(Locale.ROOT); }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
