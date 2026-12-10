package com.pranit.tenant.notification.internal.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Mail and client workspace link properties for welcome notifications.
 */
@ConfigurationProperties(prefix = "notification.mail")
public record MailNotificationProperties(
        boolean enabled,
        String from,
        String appName,
        String frontendBaseUrl
) {
}
