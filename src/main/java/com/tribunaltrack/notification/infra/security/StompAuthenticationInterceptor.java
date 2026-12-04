package com.tribunaltrack.notification.infra.security;

import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.shared.exception.AuthenticationException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Inbound STOMP channel interceptor: authenticates CONNECT and authorizes
 * SUBSCRIBE. Authentication uses the existing identity
 * {@link AccessTokenService} port (the handshake cannot carry an Authorization
 * header), and SUBSCRIBE is delegated to {@link NotificationSubscriptionAuthorizer}
 * so no topic is reachable without a per-destination decision. The original
 * token is retained only in server-side session state and reverified on every
 * SUBSCRIBE and protected delivery; CONNECT's role/grants are never reused.
 */
@Component
public class StompAuthenticationInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AccessTokenService accessTokens;
    private final NotificationSubscriptionAuthorizer subscriptions;
    private final Map<String, String> sessionTokens = new ConcurrentHashMap<>();

    public StompAuthenticationInterceptor(
            AccessTokenService accessTokens, NotificationSubscriptionAuthorizer subscriptions) {
        this.accessTokens = accessTokens;
        this.subscriptions = subscriptions;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            connect(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            subscriptions.authorize(revalidateSession(accessor.getSessionId()), accessor.getDestination());
        } else if (StompCommand.DISCONNECT.equals(accessor.getCommand())) {
            removeSession(accessor.getSessionId());
        }
        return message;
    }

    private void connect(StompHeaderAccessor accessor) {
        String sessionId = accessor.getSessionId();
        if (!StringUtils.hasText(sessionId)) {
            throw new AuthenticationException("A WebSocket session is required to connect");
        }
        String header = accessor.getFirstNativeHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith(BEARER_PREFIX)) {
            throw new AuthenticationException("A bearer access token is required to connect");
        }
        String token = header.substring(BEARER_PREFIX.length());
        AuthenticatedPrincipal principal = accessTokens.verify(token);
        if (sessionTokens.putIfAbsent(sessionId, token) != null) {
            throw new AuthenticationException("WebSocket session is already authenticated");
        }
        accessor.setUser(new StompPrincipal(principal));
        // Do not propagate the bearer token into broker/control-message headers.
        accessor.removeNativeHeader("Authorization");
    }

    AuthenticatedPrincipal revalidateSession(String sessionId) {
        String token = sessionId == null ? null : sessionTokens.get(sessionId);
        if (token == null) {
            throw new AuthenticationException("An authenticated WebSocket session is required");
        }
        return accessTokens.verify(token);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        removeSession(event.getSessionId());
    }

    private void removeSession(String sessionId) {
        if (sessionId != null) {
            sessionTokens.remove(sessionId);
        }
    }
}
