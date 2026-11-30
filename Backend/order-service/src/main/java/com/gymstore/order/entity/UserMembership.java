package com.gymstore.order.entity;

import com.gymstore.order.enums.MembershipTier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_memberships")
@Getter
@Setter
public class UserMembership {

    @Id
    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private int points = 0;

    @Column(name = "lifetime_points", nullable = false)
    private int lifetimePoints = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MembershipTier tier = MembershipTier.BRONZE;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
