package com.nova.rewards.dto;

import java.util.List;

public record RewardsResponse(long balance, long fulfilledOrders, List<String> achievements,
                              List<RewardEntryResponse> entries,
                              String disclosure) {}
