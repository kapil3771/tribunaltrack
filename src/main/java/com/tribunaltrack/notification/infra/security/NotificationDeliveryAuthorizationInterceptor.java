package com.tribunaltrack.notification.infra.security;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ExecutorChannelInterceptor;
import org.springframework.stereotype.Component;

/** Rechecks the recipient immediately before the queued update reaches the WebSocket handler. */
@Component
public class NotificationDeliveryAuthorizationInterceptor implements ExecutorChannelInterceptor {

    private final StompAuthenticationInterceptor sessions;
    private final NotificationSubscriptionAuthorizer subscriptions;

    public NotificationDeliveryAuthorizationInterceptor(StompAuthenticationInterceptor sessions,
            NotificationSubscriptionAuthorizer subscriptions) {
        this.sessions = sessions;
        this.subscriptions = subscriptions;
    }

    @Override
    public Message<?> beforeHandle(Message<?> message, MessageChannel channel, MessageHandler handler) {
        if (SimpMessageHeaderAccessor.getMessageType(message.getHeaders()) != SimpMessageType.MESSAGE) {
            return message; // Preserve connection acknowledgements, heartbeats and other control frames.
        }
        try {
            // The simple broker supplies the recipient session id, not its principal.
            subscriptions.authorize(sessions.revalidateSession(
                    SimpMessageHeaderAccessor.getSessionId(message.getHeaders())),
                    SimpMessageHeaderAccessor.getDestination(message.getHeaders()));
            return message;
        } catch (RuntimeException deniedOrUnavailable) {
            // Fail closed, including account/case lookup failures. Do not log tokens or payloads.
            return null;
        }
    }
}
