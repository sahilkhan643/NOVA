package com.nova.config;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

final class JwtSigningKey {
    private JwtSigningKey() {}

    static SecretKey create(String secret, boolean local) {
        if (secret == null || secret.isBlank()) {
            if (!local) throw invalid();
            byte[] ephemeral = new byte[32];
            new SecureRandom().nextBytes(ephemeral);
            return new SecretKeySpec(ephemeral, "HmacSHA256");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        String normalized = secret.toLowerCase(Locale.ROOT);
        if (bytes.length < 32 || secret.length() > 512 || !secret.equals(secret.strip())
                || secret.chars().distinct().count() < 12
                || normalized.startsWith("nova-local-") || normalized.startsWith("replace-")
                || normalized.startsWith("change") || normalized.startsWith("your-")
                || normalized.contains("example")) {
            throw invalid();
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("JWT_SECRET must be a private random value of at least 32 bytes");
    }
}
