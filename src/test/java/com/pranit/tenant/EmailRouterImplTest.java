package com.pranit.tenant;

import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.TenantWelcomeEvent;
import com.pranit.tenant.notification.api.UserWelcomeEvent;
import com.pranit.tenant.notification.internal.handler.TenantWelcomeEmailHandler;
import com.pranit.tenant.notification.internal.handler.UserWelcomeEmailHandler;
import com.pranit.tenant.notification.internal.properties.MailNotificationProperties;
import com.pranit.tenant.notification.internal.router.EmailRouterImpl;
import com.pranit.tenant.notification.internal.service.EmailTemplateSender;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.util.List;
import java.util.Properties;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies SOLID Strategy-based {@link EmailRouterImpl} dispatching both
 * {@code USER_WELCOME} and {@code TENANT_WELCOME} emails on Java 25 virtual threads.
 */
class EmailRouterImplTest {

    @Test
    void dispatchesUserAndTenantWelcomeTemplatesOnVirtualThreads() {
        final JavaMailSender mailSender = mock(JavaMailSender.class);
        final SpringTemplateEngine templateEngine = mock(SpringTemplateEngine.class);
        final MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));

        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        when(templateEngine.process(any(String.class), any(Context.class)))
                .thenReturn("<html><body>Welcome</body></html>");

        final var sender = new EmailTemplateSender(
                mailSender,
                templateEngine,
                new MailNotificationProperties(
                        true,
                        "no-reply@acme.com",
                        "Multi-Tenant Workspace",
                        "https://app.example.com"
                )
        );

        final var router = new EmailRouterImpl(
                List.of(new UserWelcomeEmailHandler(sender), new TenantWelcomeEmailHandler(sender)),
                sender,
                Executors.newVirtualThreadPerTaskExecutor()
        );

        assertThat(router.buildLoginLink("acme")).isEqualTo("https://app.example.com/login?companyCode=acme");
        assertThat(router.buildRegistrationLink("acme")).isEqualTo("https://app.example.com/register?companyCode=acme");

        router.sendAsync(UserWelcomeEvent.builder()
                .email("alice@acme.com")
                .username("alice")
                .companyCode("acme")
                .loginLink(router.buildLoginLink("acme"))
                .build(), EmailPurpose.USER_WELCOME).join();

        router.sendAsync(TenantWelcomeEvent.builder()
                .email("admin@acme.com")
                .companyName("Acme Corp")
                .companyCode("acme")
                .adminUsername("acme_admin")
                .loginLink(router.buildLoginLink("acme"))
                .registrationLink(router.buildRegistrationLink("acme"))
                .build(), EmailPurpose.TENANT_WELCOME).join();

        verify(templateEngine).process(eq("user-welcome-email"), any(Context.class));
        verify(templateEngine).process(eq("tenant-welcome-email"), any(Context.class));
        verify(mailSender, times(2)).send(mimeMessage);
    }
}
