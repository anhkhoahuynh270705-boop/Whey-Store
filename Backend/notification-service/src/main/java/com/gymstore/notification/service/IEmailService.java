package com.gymstore.notification.service;

import java.util.Map;

public interface IEmailService {

    void sendVerificationCode(String to, String code);

    void sendTemplateEmail(String messageId, String to, String subject,
            String templateName, Map<String, Object> variables,
            String orderId, String userId);

    void sendTemplateEmail(String messageId, String to, String subject,
            String templateName, Map<String, Object> variables,
            String orderId, String userId, String attachmentName,
            String attachmentContentType, byte[] attachment);
}
