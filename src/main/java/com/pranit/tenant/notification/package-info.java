/**
 * Notification module dedicated exclusively to sending welcome emails via {@code JavaMailSender}
 * and Thymeleaf templates on Java 25 virtual threads when a new user registers.
 */
@ApplicationModule(
        displayName = "Notification",
        allowedDependencies = {"shared"}
)
package com.pranit.tenant.notification;

import org.springframework.modulith.ApplicationModule;
