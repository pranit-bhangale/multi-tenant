package com.pranit.tenant.notification.internal.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Configures a dedicated Java 25 virtual-thread executor for non-blocking SMTP welcome email delivery.
 */
@Configuration
public class MailAsyncConfiguration {

    /**
     * @return virtual-thread {@link ExecutorService} for {@code CompletableFuture} mail tasks
     */
    @Bean(name = "mailVirtualExecutor", destroyMethod = "close")
    public ExecutorService mailVirtualExecutor() {
        return Executors.newThreadPerTaskExecutor(Thread
                .ofVirtual()
                .name("welcome-mail-", 0)
                .factory());
    }
}
