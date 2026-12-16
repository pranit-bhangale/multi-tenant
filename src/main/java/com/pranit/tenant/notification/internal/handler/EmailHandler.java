package com.pranit.tenant.notification.internal.handler;

import com.pranit.tenant.notification.api.EmailEvent;
import com.pranit.tenant.notification.api.EmailPurpose;

/**
 * Strategy interface for sending a specific {@link EmailEvent} subtype (Open/Closed Principle).
 *
 * @param <T> concrete {@link EmailEvent} subtype handled by this strategy
 */
public interface EmailHandler<T extends EmailEvent> {

    EmailPurpose supports();

    Class<T> eventType();

    void handle(T event);
}
