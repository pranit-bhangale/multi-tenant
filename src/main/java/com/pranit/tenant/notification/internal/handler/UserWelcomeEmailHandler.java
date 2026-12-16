package com.pranit.tenant.notification.internal.handler;

import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.UserWelcomeEvent;
import com.pranit.tenant.notification.internal.service.EmailTemplateSender;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * {@link EmailHandler} strategy dispatching {@code USER_WELCOME} emails on user registration.
 */
@Component
@RequiredArgsConstructor
public final class UserWelcomeEmailHandler implements EmailHandler<UserWelcomeEvent> {

    private static final String TEMPLATE = "user-welcome-email";

    private final EmailTemplateSender templateSender;

    @Override
    public EmailPurpose supports() {
        return EmailPurpose.USER_WELCOME;
    }

    @Override
    public Class<UserWelcomeEvent> eventType() {
        return UserWelcomeEvent.class;
    }

    @Override
    public void handle(final UserWelcomeEvent event) {
        final String loginLink = (event.loginLink() == null || event.loginLink().isBlank())
                ? templateSender.frontendBaseUrl() + "/login?companyCode=" + event.companyCode()
                : event.loginLink();
        templateSender.sendTemplate(
                event.email(),
                "Welcome to " + templateSender.appName(),
                TEMPLATE,
                Map.of(
                        "username", event.username(),
                        "companyCode", event.companyCode(),
                        "loginLink", loginLink
                )
        );
    }
}
