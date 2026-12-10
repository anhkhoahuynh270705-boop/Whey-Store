package com.gymstore.aichat.repository;

import com.gymstore.aichat.entity.AiChatSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiChatSessionRepository extends JpaRepository<AiChatSession, UUID> {}
