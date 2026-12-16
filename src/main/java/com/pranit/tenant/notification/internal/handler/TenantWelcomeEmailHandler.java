package com.pranit.tenant.notification.internal.handler;

import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.TenantWelcomeEvent;
import com.pranit.tenant.notification.internal.service.EmailTemplateSender;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * {@link EmailHandler} strategy dispatching {@code TENANT_WELCOME} emails upon tenant approval
 * with workspace login and client registration links.
 */
@Component
@RequiredArgsConstructor
public final class TenantWelcomeEmailHandler implements EmailHandler<TenantWelcomeEvent> {

    private static final String TEMPLATE = "tenant-welcome-email";

    private final EmailTemplateSender templateSender;

    @Override
    public EmailPurpose supports() {
        return EmailPurpose.TENANT_WELCOME;
    }

    @Override
    public Class<TenantWelcomeEvent> eventType() {
        return TenantWelcomeEvent.class;
    }

    @Override
    public void handle(final TenantWelcomeEvent event) {
        final String loginLink = (event.loginLink() == null || event.loginLink().isBlank())
                ? templateSender.frontendBaseUrl() + "/login?companyCode=" + event.companyCode()
                : event.loginLink();
        final String registrationLink = (event.registrationLink() == null || event.registrationLink().isBlank())
                ? templateSender.frontendBaseUrl() + "/register?companyCode=" + event.companyCode()
                : event.registrationLink();

        templateSender.sendTemplate(
                event.email(),
                "Your tenant workspace is activated & ready!",
                TEMPLATE,
                Map.of(
                        "companyName", event.companyName(),
                        "companyCode", event.companyCode(),
                        "adminUsername", event.adminUsername(),
                        "loginLink", loginLink,
                        "registrationLink", registrationLink
                )
        );
    }
}
