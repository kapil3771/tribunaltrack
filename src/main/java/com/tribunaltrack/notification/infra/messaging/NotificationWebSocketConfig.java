package com.tribunaltrack.notification.infra.messaging;

import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.shared.exception.AuthenticationException;
import java.security.Principal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP endpoint and broker for the documented notification topics (Blueprint
 * §11). Only the three implemented outbound destinations are brokered; no inbound
 * application destination and no per-topic authorization rule is registered,
 * because none is documented.
 *
 * <p>The HTTP handshake is permitted by
 * {@code NotificationWebSocketSecurityConfig} because a browser cannot attach an
 * Authorization header to a WebSocket upgrade. Authentication instead happens on
 * the STOMP CONNECT frame using the existing identity
 * {@link AccessTokenService} port, so it is neither weakened nor duplicated, and
 * no Identity internals are modified. A session that never presents a valid
 * token cannot complete CONNECT and therefore cannot subscribe to any topic.
 */
@Configuration
@EnableWebSocketMessageBroker
public class NotificationWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AccessTokenService accessTokens;
    private final String[] allowedOriginPatterns;

    public NotificationWebSocketConfig(AccessTokenService accessTokens,
            @Value("${notification.websocket.allowed-origin-patterns}") String[] allowedOriginPatterns) {
        this.accessTokens = accessTokens;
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
        registration.interceptors(new ConnectAuthenticationInterceptor());
    }

    /** Binds a verified identity to the STOMP session during CONNECT. */
    private final class ConnectAuthenticationInterceptor implements ChannelInterceptor {

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
                accessor.setUser(authenticate(accessor));
            }
            return message;
        }

        private Principal authenticate(StompHeaderAccessor accessor) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (!StringUtils.hasText(header) || !header.startsWith(BEARER_PREFIX)) {
                throw new AuthenticationException("A bearer access token is required to connect");
            }
            var principal = accessTokens.verify(header.substring(BEARER_PREFIX.length()));
            return new StompPrincipal(principal.username());
        }
    }

    private record StompPrincipal(String name) implements Principal {

        @Override
        public String getName() {
            return name;
        }
    }
}
