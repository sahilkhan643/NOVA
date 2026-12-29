package com.nova.auth.repository;

import com.nova.auth.entity.UserAccount;
import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    Optional<UserAccount> findByReferralCodeIgnoreCase(String referralCode);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByIdAndStatusAndTokenVersion(Long id, String status, long tokenVersion);
    List<UserAccount> findTop200ByOrderByCreatedAtDesc();
    long countByStatus(String status);

    @Query("select count(distinct user.id) from UserAccount user join user.roles role where user.status = 'ACTIVE' and role.name = 'ADMIN'")
    long countActiveAdministrators();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from UserAccount user join user.roles role where user.status = 'ACTIVE' and role.name = 'ADMIN' order by user.id")
    List<UserAccount> lockActiveAdministrators();
}
