package com.nova.auth.repository;

import com.nova.auth.entity.RevokedAccessToken;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedAccessTokenRepository extends JpaRepository<RevokedAccessToken, String> {
    int deleteByExpiresAtBefore(Instant instant);
}
