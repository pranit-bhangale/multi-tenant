package com.pranit.tenant.notification.internal.service;

import com.pranit.tenant.notification.internal.properties.MailNotificationProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Single-responsibility SMTP/Thymeleaf renderer and sender for welcome notifications.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public final class EmailTemplateSender {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final MailNotificationProperties properties;

    /**
     * Renders a Thymeleaf HTML template and delivers it via {@link JavaMailSender}.
     */
    public void sendTemplate(
            final String recipient,
            final String subject,
            final String templateName,
            final Map<String, Object> variables
    ) {
        if (!properties.enabled()) {
            log.info("Mail delivery disabled (notification.mail.enabled=false); skipping '{}' to '{}'",
                    templateName, recipient);
            return;
        }

        final Context context = new Context();
        context.setVariables(variables);
        context.setVariable("appName", properties.appName());
        final String html = templateEngine.process(templateName, context);

        final MimeMessage message = mailSender.createMimeMessage();
        try {
            final MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.from());
            helper.setTo(recipient);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Sent '{}' welcome email to '{}'", templateName, recipient);
        } catch (final MessagingException ex) {
            throw new IllegalStateException("Failed to prepare email message for " + recipient, ex);
        }
    }

    public String appName() {
        return properties.appName();
    }

    public String frontendBaseUrl() {
        final String base = properties.frontendBaseUrl();
        if (base == null || base.isBlank()) {
            return "http://localhost:3000";
        }
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }
}
