package com.nova.config;

import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtSigningKeyTest {
    @Test
    void nonLocalProfilesRequirePrivateKey() {
        assertThrows(IllegalArgumentException.class, () -> JwtSigningKey.create("", false));
        assertThrows(IllegalArgumentException.class, () -> JwtSigningKey.create("x".repeat(40), false));
        assertThrows(IllegalArgumentException.class, () -> JwtSigningKey.create("replace-" + UUID.randomUUID(), false));
        assertEquals("HmacSHA256", JwtSigningKey.create(UUID.randomUUID() + ":" + UUID.randomUUID(), false).getAlgorithm());
    }

    @Test
    void missingLocalKeyIsRandomForEachProcess() {
        var first = JwtSigningKey.create("", true).getEncoded();
        var second = JwtSigningKey.create("", true).getEncoded();
        assertNotEquals(java.util.HexFormat.of().formatHex(first), java.util.HexFormat.of().formatHex(second));
    }
}
