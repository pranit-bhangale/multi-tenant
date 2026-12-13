package com.pranit.tenant.tenancy.internal.infrastructure.sse;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * Subscribes this application instance to the shared Redis Pub/Sub channel for tenant
 * provisioning SSE events whenever a {@link RedisConnectionFactory} is available.
 */
@Configuration
@ConditionalOnBean(RedisConnectionFactory.class)
public class RedisSseConfiguration {

    @Bean
    public RedisMessageListenerContainer provisioningSseMessageListenerContainer(
            final RedisConnectionFactory connectionFactory,
            final ProvisioningSseEventBridge eventBridge
    ) {
        final RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, _) -> eventBridge.onRedisMessage
                (new String(message.getBody(), StandardCharsets.UTF_8)), ChannelTopic.of(ProvisioningSseEventBridge.CHANNEL)
        );
        return container;
    }
}
