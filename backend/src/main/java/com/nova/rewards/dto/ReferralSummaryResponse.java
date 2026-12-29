package com.nova.rewards.dto;

public record ReferralSummaryResponse(String referralCode, long totalReferrals, long qualifiedReferrals,
                                      long pendingReferrals, String disclosure) {}
