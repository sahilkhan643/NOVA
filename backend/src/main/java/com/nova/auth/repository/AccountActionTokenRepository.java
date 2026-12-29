package com.nova.auth.repository;

import com.nova.auth.entity.AccountActionToken;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountActionTokenRepository extends JpaRepository<AccountActionToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from AccountActionToken token where token.tokenHash = :hash and token.purpose = :purpose")
    Optional<AccountActionToken> findByHashAndPurposeForUpdate(@Param("hash") String hash,
                                                                @Param("purpose") String purpose);

    void deleteByUser_IdAndPurposeAndConsumedAtIsNull(Long userId, String purpose);
    void deleteByExpiresAtBefore(java.time.Instant cutoff);
}
