package com.gymstore.order.service;

import com.gymstore.order.dto.response.MembershipDto;
import com.gymstore.order.entity.MembershipPointLog;
import com.gymstore.order.entity.Order;
import com.gymstore.order.entity.UserMembership;
import com.gymstore.order.enums.MembershipTier;
import com.gymstore.order.repository.MembershipPointLogRepository;
import com.gymstore.order.repository.UserMembershipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Slf4j
@Service
@RequiredArgsConstructor
public class MembershipService {

    private static final BigDecimal VND_PER_POINT = BigDecimal.valueOf(10_000);

    private final UserMembershipRepository membershipRepo;
    private final MembershipPointLogRepository pointLogRepo;

    @Transactional(readOnly = true)
    public MembershipDto getMembership(String userId) {
        if (userId == null || userId.isBlank()) {
            return toDto("", 0, 0, MembershipTier.BRONZE);
        }
        return membershipRepo.findById(userId)
                .map(m -> toDto(m.getUserId(), m.getPoints(), m.getLifetimePoints(), m.getTier()))
                .orElseGet(() -> toDto(userId, 0, 0, MembershipTier.BRONZE));
    }

    @Transactional
    public int awardPointsForOrder(Order order) {
        if (order == null || order.getId() == null || order.getUserId() == null || order.getUserId().isBlank()) {
            return 0;
        }
        if (pointLogRepo.existsByOrderId(order.getId())) {
            return 0;
        }
        BigDecimal total = order.getTotalAmount() != null ? order.getTotalAmount() : BigDecimal.ZERO;
        int earned = total.divide(VND_PER_POINT, 0, RoundingMode.DOWN).intValue();
        if (earned <= 0) {
            return 0;
        }

        UserMembership membership = membershipRepo.findById(order.getUserId()).orElseGet(() -> {
            UserMembership created = new UserMembership();
            created.setUserId(order.getUserId());
            return created;
        });

        membership.setPoints(membership.getPoints() + earned);
        membership.setLifetimePoints(membership.getLifetimePoints() + earned);
        membership.setTier(MembershipTier.fromLifetimePoints(membership.getLifetimePoints()));
        membershipRepo.save(membership);

        MembershipPointLog pointLog = new MembershipPointLog();
        pointLog.setUserId(order.getUserId());
        pointLog.setOrderId(order.getId());
        pointLog.setOrderNumber(order.getOrderNumber());
        pointLog.setPointsDelta(earned);
        pointLog.setReason("Tích điểm đơn hàng #" + order.getOrderNumber());
        pointLogRepo.save(pointLog);

        order.setPointsEarned(earned);
        log.info("Awarded {} points to user {} for order {} (tier={})",
                earned, order.getUserId(), order.getOrderNumber(), membership.getTier());
        return earned;
    }

    private MembershipDto toDto(String userId, int points, int lifetimePoints, MembershipTier tier) {
        MembershipTier next = tier.nextTier();
        return new MembershipDto(
                userId,
                points,
                lifetimePoints,
                tier.name(),
                tier.getLabel(),
                tier.getDiscountPercent(),
                next != null ? next.name() : null,
                next != null ? next.getLabel() : null,
                next != null ? Math.max(0, next.getMinPoints() - lifetimePoints) : null
        );
    }
}
