package com.tribunaltrack.notification.infra.messaging;

import com.tribunaltrack.notification.infra.security.StompAuthenticationInterceptor;
import com.tribunaltrack.notification.infra.security.NotificationDeliveryAuthorizationInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP endpoint and broker for the documented notification topics (Blueprint
 * §11). Only the three implemented outbound destinations are brokered; no inbound
 * application destination is registered. Subscription authorization is enforced
 * per destination by {@link StompAuthenticationInterceptor} (see
 * {@code NotificationSubscriptionAuthorizer}).
 *
 * <p>The HTTP handshake is permitted by
 * {@code NotificationWebSocketSecurityConfig} because a browser cannot attach an
 * Authorization header to a WebSocket upgrade. Authentication instead happens on
 * the STOMP CONNECT frame using the existing identity
 * {@code AccessTokenService} port, so it is neither weakened nor duplicated. A
 * session that never presents a valid token cannot complete CONNECT, and a
 * connected session may only subscribe to destinations its identity is
 * authorized for.
 */
@Configuration
@EnableWebSocketMessageBroker
public class NotificationWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthenticationInterceptor authenticationInterceptor;
    private final NotificationDeliveryAuthorizationInterceptor deliveryInterceptor;
    private final String[] allowedOriginPatterns;

    public NotificationWebSocketConfig(StompAuthenticationInterceptor authenticationInterceptor,
            NotificationDeliveryAuthorizationInterceptor deliveryInterceptor,
            @Value("${notification.websocket.allowed-origin-patterns}") String[] allowedOriginPatterns) {
        this.authenticationInterceptor = authenticationInterceptor;
        this.deliveryInterceptor = deliveryInterceptor;
        this.allowedOriginPatterns = allowedOriginPatterns;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/notifications").setAllowedOriginPatterns(allowedOriginPatterns);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authenticationInterceptor);
    }

    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(deliveryInterceptor);
    }
}
