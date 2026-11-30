package com.gymstore.notification.service.impl;

import com.gymstore.common.idempotency.IdempotencyExecutor;
import com.gymstore.notification.entity.EmailLog;
import com.gymstore.notification.enums.EmailStatus;
import com.gymstore.notification.mapper.EmailMapper;
import com.gymstore.notification.repository.EmailLogRepository;
import com.gymstore.notification.service.IEmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.LocalDateTime;
import java.util.Map;

@Service
public class EmailServiceImpl implements IEmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailServiceImpl.class);

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final EmailLogRepository emailLogRepository;
    private final EmailMapper emailMapper;
    private final IdempotencyExecutor idempotency;

    @Value("${mail.from:noreply@gymstore.local}")
    private String fromAddress;

    @Override
    public void sendVerificationCode(String to, String code) {
        try {
            Context context = new Context();
            context.setVariable("code", code);
            String htmlBody = templateEngine.process("email-verification", context);
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject("Mã xác thực email | GymStore");
            helper.setText(htmlBody, true);
            mailSender.send(message);
            log.info("Sent email verification code to {}", to);
        } catch (MessagingException | RuntimeException ex) {
            log.error("Error sending email verification code: {}", ex.getMessage());
            throw new RuntimeException("Không thể gửi email xác thực", ex);
        }
    }

    public EmailServiceImpl(JavaMailSender mailSender, TemplateEngine templateEngine,
            EmailLogRepository emailLogRepository, EmailMapper emailMapper, IdempotencyExecutor idempotency) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.emailLogRepository = emailLogRepository;
        this.emailMapper = emailMapper;
        this.idempotency = idempotency;
    }

    @Override
    @Transactional(timeout = 30)
    public void sendTemplateEmail(String messageId, String to, String subject,
            String templateName, Map<String, Object> variables,
            String orderId, String userId) {
        sendTemplateEmail(messageId, to, subject, templateName, variables, orderId, userId,
                null, null, null);
    }

    @Override
    @Transactional(timeout = 30)
    public void sendTemplateEmail(String messageId, String to, String subject,
            String templateName, Map<String, Object> variables,
            String orderId, String userId, String attachmentName,
            String attachmentContentType, byte[] attachment) {
        idempotency.execute("email:" + templateName, orderId, Map.of("to", to, "subject", subject), Boolean.class, () -> {
            EmailLog existing = emailLogRepository.findByMessageId(messageId).orElse(null);
            if (existing != null && existing.getStatus() == EmailStatus.SENT) {
                return true;
            }
            EmailLog logEntry = existing != null ? existing : emailMapper.toEmailLog(messageId, to, subject, templateName, orderId, userId);
            try {
                Context ctx = new Context();
                ctx.setVariables(variables);
                String htmlBody = templateEngine.process(templateName, ctx);

                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(fromAddress);
                helper.setTo(to);
                helper.setSubject(subject);
                helper.setText(htmlBody, true);
                if (attachment != null && attachment.length > 0) {
                    helper.addAttachment(attachmentName, new ByteArrayResource(attachment), attachmentContentType);
                }

                mailSender.send(message);

                logEntry.setStatus(EmailStatus.SENT);
                logEntry.setSentAt(LocalDateTime.now());
                log.info("Sent email {} → {} (orderId={})", templateName, to, orderId);
            } catch (MessagingException | RuntimeException ex) {
                log.error("Error sending email (messageId={}): {}", messageId, ex.getMessage());
                logEntry.setStatus(EmailStatus.FAILED);
                logEntry.setErrorMessage(ex.getMessage());
                throw new RuntimeException("Failed to send email: " + ex.getMessage(), ex);
            }
            emailLogRepository.save(logEntry);
            return true;
        });
    }
}
