package com.gymstore.order.repository;

import com.gymstore.order.entity.MembershipPointLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipPointLogRepository extends JpaRepository<MembershipPointLog, Long> {
    boolean existsByOrderId(Long orderId);
}
