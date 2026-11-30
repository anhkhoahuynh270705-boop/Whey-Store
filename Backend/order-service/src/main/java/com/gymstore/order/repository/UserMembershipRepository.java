package com.gymstore.order.repository;

import com.gymstore.order.entity.UserMembership;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserMembershipRepository extends JpaRepository<UserMembership, String> {
}
