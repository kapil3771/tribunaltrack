package com.tribunaltrack.notification.app;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Binds outbox delivery configuration and exposes the retry policy (NOTIF-002). */
@Configuration
@EnableConfigurationProperties(NotificationDeliveryProperties.class)
public class NotificationDeliveryConfig {

    @Bean
    public NotificationRetryPolicy notificationRetryPolicy(NotificationDeliveryProperties properties) {
        return new NotificationRetryPolicy(properties);
    }
}
