package com.nova.rewards.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.notifications.service.NotificationService;
import com.nova.orders.entity.CustomerOrder;
import com.nova.rewards.dto.ReferralSummaryResponse;
import com.nova.rewards.entity.Referral;
import com.nova.rewards.entity.RewardLedgerEntry;
import com.nova.rewards.repository.ReferralRepository;
import com.nova.rewards.repository.RewardLedgerRepository;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ReferralService {
    private final ReferralRepository referrals;
    private final UserAccountRepository users;
    private final RewardLedgerRepository ledger;
    private final NotificationService notifications;
    private final int referralPoints;

    public ReferralService(ReferralRepository referrals, UserAccountRepository users,
                           RewardLedgerRepository ledger, NotificationService notifications,
                           @Value("${nova.rewards.referral-points:0}") int referralPoints) {
        this.referrals = referrals;
        this.users = users;
        this.ledger = ledger;
        this.notifications = notifications;
        this.referralPoints = Math.max(0, Math.min(referralPoints, 10000));
    }

    public void attachReferral(UserAccount newUser, String referralCode) {
        if (referralCode == null || referralCode.isBlank()) return;
        UserAccount referrer = users.findByReferralCodeIgnoreCase(referralCode.strip())
                .filter(user -> "ACTIVE".equals(user.getStatus()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Referral code is invalid"));
        if (referrer.getId().equals(newUser.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot use your own referral code");
        }
        referrals.save(new Referral(referrer, newUser));
    }

    public void qualifyOnFirstFulfilledOrder(CustomerOrder order) {
        Referral referral = referrals.findByReferredUserForUpdate(order.getUser().getId())
                .filter(item -> "PENDING".equals(item.getStatus())).orElse(null);
        if (referral == null) return;
        referral.qualify(Instant.now());
        if (referralPoints > 0 && !ledger.existsByOrder_IdAndEventType(order.getId(), "REFERRAL_REWARD")) {
            ledger.save(new RewardLedgerEntry(referral.getReferrer(), order, "REFERRAL_REWARD", referralPoints));
            notifications.publish(referral.getReferrer(), "REFERRAL_REWARD", "Referral earned NOVA points",
                    "A referred account completed its first fulfilled order. " + referralPoints
                            + " demo points were added; points have no cash value.");
        }
    }

    @Transactional(readOnly = true)
    public ReferralSummaryResponse summary(Long userId) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        long total = referrals.countByReferrer_Id(userId);
        long qualified = referrals.countByReferrer_IdAndStatus(userId, "QUALIFIED");
        return new ReferralSummaryResponse(user.getReferralCode(), total, qualified, total - qualified,
                referralPoints == 0
                        ? "Referral links are recorded once per new account and qualify after its first fulfilled order. Referral points are disabled until NOVA_REFERRAL_POINTS is configured."
                        : "Only the referrer earns configured demo points after a referred account's first fulfilled order. Points have no cash value.");
    }
}
