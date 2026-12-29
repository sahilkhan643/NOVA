package com.nova.rewards.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.notifications.service.NotificationService;
import com.nova.orders.entity.CustomerOrder;
import com.nova.orders.repository.OrderRepository;
import com.nova.rewards.dto.RewardEntryResponse;
import com.nova.rewards.dto.RewardsResponse;
import com.nova.rewards.entity.RewardLedgerEntry;
import com.nova.rewards.repository.RewardLedgerRepository;
import com.nova.rewards.service.ReferralService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class RewardsService {
    private static final BigDecimal UNITS_PER_POINT = new BigDecimal("100");
    private final RewardLedgerRepository ledger;
    private final UserAccountRepository users;
    private final NotificationService notifications;
    private final OrderRepository orders;
    private final ReferralService referrals;

    public RewardsService(RewardLedgerRepository ledger, UserAccountRepository users, NotificationService notifications,
                          OrderRepository orders, ReferralService referrals) {
        this.ledger = ledger;
        this.users = users;
        this.notifications = notifications;
        this.orders = orders;
        this.referrals = referrals;
    }

    public void awardForFulfilledOrder(CustomerOrder order) {
        referrals.qualifyOnFirstFulfilledOrder(order);
        if (ledger.existsByOrder_IdAndEventType(order.getId(), "ORDER_FULFILLED")) return;
        int points = order.getSubtotal().divideToIntegralValue(UNITS_PER_POINT).intValue();
        if (points < 1) return;
        ledger.save(new RewardLedgerEntry(order.getUser(), order, "ORDER_FULFILLED", points));
        notifications.publish(order.getUser(), "REWARD_EARNED", "NOVA points earned",
                order.getOrderNumber() + " earned " + points + " demo points. Points have no cash value.");
    }

    @Transactional(readOnly = true)
    public RewardsResponse get(Long userId) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        long fulfilledOrders = orders.countByUser_IdAndStatus(userId, "FULFILLED");
        List<String> achievements = new ArrayList<>();
        if (fulfilledOrders >= 1) achievements.add("First fulfilled order");
        if (fulfilledOrders >= 5) achievements.add("Five fulfilled orders");
        long balance = ledger.balance(user.getId());
        List<RewardEntryResponse> entries = ledger.findTop100ByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(RewardEntryResponse::from).toList();
        return new RewardsResponse(balance, fulfilledOrders, achievements, entries,
                "Local demo points: one point per 100 order-currency units on admin-marked fulfilled records. Referral points are optional and only go to the referrer after a referred account's first fulfilled order. Points have no cash value; payment processing is excluded.");
    }
}
