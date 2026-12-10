package com.gymstore.aichat.repository;

import com.gymstore.aichat.entity.AiChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {

    @Query("select message from AiChatMessage message "
            + "where message.session.id = :sessionId "
            + "order by message.createdAt desc, message.id desc")
    List<AiChatMessage> findRecentBySessionId(@Param("sessionId") UUID sessionId, Pageable pageable);
}
