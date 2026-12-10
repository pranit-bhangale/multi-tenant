package com.pranit.tenant.notification.internal.router;

import com.pranit.tenant.notification.api.EmailEvent;
import com.pranit.tenant.notification.api.EmailPurpose;
import com.pranit.tenant.notification.api.EmailRouter;
import com.pranit.tenant.notification.internal.handler.EmailHandler;
import com.pranit.tenant.notification.internal.service.EmailTemplateSender;
import com.pranit.tenant.shared.api.exception.InvalidDomainRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * SOLID Strategy-based {@link EmailRouter} routing welcome notifications by {@link EmailPurpose}
 * onto Java 25 virtual threads via {@link CompletableFuture}.
 */
@Slf4j
@Service
public final class EmailRouterImpl implements EmailRouter {

    private final Map<EmailPurpose, EmailHandler<? extends EmailEvent>> handlers;
    private final EmailTemplateSender templateSender;
    private final ExecutorService mailVirtualExecutor;

    public EmailRouterImpl(
            final List<EmailHandler<? extends EmailEvent>> handlerList,
            final EmailTemplateSender templateSender,
            @Qualifier("mailVirtualExecutor") final ExecutorService mailVirtualExecutor
    ) {
        this.handlers = handlerList.stream()
                .collect(Collectors.toUnmodifiableMap(EmailHandler::supports, Function.identity()));
        this.templateSender = templateSender;
        this.mailVirtualExecutor = mailVirtualExecutor;
    }

    @Override
    public CompletableFuture<Void> sendAsync(final EmailEvent event, final EmailPurpose purpose) {
        final EmailHandler<? extends EmailEvent> handler = handlers.get(purpose);
        if (handler == null) {
            throw new InvalidDomainRequestException("Unsupported email purpose: " + purpose);
        }
        return CompletableFuture.runAsync(() -> dispatchTyped(handler, event), mailVirtualExecutor)
                .exceptionally(ex -> {
                    log.warn("Failed to deliver {} email to '{}': {}",
                            purpose, event.email(), ex.getMessage());
                    return null;
                });
    }

    @Override
    public void send(final EmailEvent event, final EmailPurpose purpose) {
        sendAsync(event, purpose);
    }

    @Override
    public String buildLoginLink(final String companyCode) {
        return templateSender.frontendBaseUrl() + "/login?companyCode=" + encode(companyCode);
    }

    @Override
    public String buildRegistrationLink(final String companyCode) {
        return templateSender.frontendBaseUrl() + "/register?companyCode=" + encode(companyCode);
    }

    private <T extends EmailEvent> void dispatchTyped(
            final EmailHandler<T> handler,
            final EmailEvent event
    ) {
        if (!handler.eventType().isInstance(event)) {
            throw new InvalidDomainRequestException(
                    "Event type " + event.getClass().getSimpleName()
                            + " does not match handler for " + handler.supports());
        }
        handler.handle(handler.eventType().cast(event));
    }

    private String encode(final String value) {
        return URLEncoder.encode(value == null ? "" : value.trim(), StandardCharsets.UTF_8);
    }
}
