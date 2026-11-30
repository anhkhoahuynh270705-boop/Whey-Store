package com.gymstore.notification.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final Map<String, List<WebSocketSession>> userSessions = new ConcurrentHashMap<>();
    private final Set<WebSocketSession> allSessions = ConcurrentHashMap.newKeySet();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        allSessions.add(session);
        String userId = extractUserId(session);
        if (userId != null && !userId.isBlank()) {
            userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(session);
            session.getAttributes().put("userId", userId);
            log.info("WebSocket connected for userId: {} (session: {})", userId, session.getId());
        } else {
            log.info("WebSocket connected anonymous (session: {})", session.getId());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        allSessions.remove(session);
        String userId = (String) session.getAttributes().get("userId");
        if (userId != null) {
            List<WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                }
            }
            log.info("WebSocket disconnected for userId: {} (session: {})", userId, session.getId());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        if ("ping".equalsIgnoreCase(message.getPayload())) {
            try {
                session.sendMessage(new TextMessage("pong"));
            } catch (IOException e) {
                log.error("Failed to send pong", e);
            }
        }
    }

    public void sendToUser(String userId, Object payload) {
        if (userId == null) return;
        List<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            log.debug("No active WebSocket session for user: {}", userId);
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(payload);
            TextMessage textMessage = new TextMessage(json);
            for (WebSocketSession s : sessions) {
                if (s.isOpen()) {
                    s.sendMessage(textMessage);
                }
            }
            log.info("Sent WebSocket notification to userId: {}", userId);
        } catch (Exception e) {
            log.error("Error sending WebSocket message to user: {}", userId, e);
        }
    }

    private String extractUserId(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null || uri.getQuery() == null) return null;
        for (String param : uri.getQuery().split("&")) {
            String[] kv = param.split("=", 2);
            if (kv.length == 2) {
                if ("userId".equalsIgnoreCase(kv[0])) {
                    return kv[1];
                }
                if ("token".equalsIgnoreCase(kv[0])) {
                    try {
                        String token = kv[1];
                        String[] parts = token.split("\\.");
                        if (parts.length >= 2) {
                            String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
                            Map map = objectMapper.readValue(payload, Map.class);
                            return (String) map.get("sub");
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        return null;
    }
}
