package com.gymstore.order.dto.response;

public record MembershipDto(
        String userId,
        int points,
        int lifetimePoints,
        String tier,
        String tierLabel,
        int discountPercent,
        String nextTier,
        String nextTierLabel,
        Integer pointsToNextTier
) {}
