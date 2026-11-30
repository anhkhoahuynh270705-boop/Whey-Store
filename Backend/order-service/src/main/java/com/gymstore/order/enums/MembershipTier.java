package com.gymstore.order.enums;

import lombok.Getter;

@Getter
public enum MembershipTier {
    BRONZE(0, 0, "Thành viên Đồng"),
    SILVER(100, 3, "Thành viên Bạc"),
    GOLD(500, 5, "Thành viên Vàng"),
    PLATINUM(2000, 10, "Thành viên Bạch kim");

    private final int minPoints;
    private final int discountPercent;
    private final String label;

    MembershipTier(int minPoints, int discountPercent, String label) {
        this.minPoints = minPoints;
        this.discountPercent = discountPercent;
        this.label = label;
    }

    public static MembershipTier fromLifetimePoints(int lifetimePoints) {
        if (lifetimePoints >= PLATINUM.minPoints) return PLATINUM;
        if (lifetimePoints >= GOLD.minPoints) return GOLD;
        if (lifetimePoints >= SILVER.minPoints) return SILVER;
        return BRONZE;
    }

    public MembershipTier nextTier() {
        return switch (this) {
            case BRONZE -> SILVER;
            case SILVER -> GOLD;
            case GOLD -> PLATINUM;
            case PLATINUM -> null;
        };
    }
}
