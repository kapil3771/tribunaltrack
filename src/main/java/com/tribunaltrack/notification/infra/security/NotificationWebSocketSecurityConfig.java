package com.tribunaltrack.notification.infra.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Ordered filter chain for the STOMP handshake path (Blueprint §11).
 *
 * <p>The handshake is a plain HTTP upgrade that cannot carry the stateless JWT
 * Authorization header, so it is permitted to reach the STOMP endpoint where the
 * CONNECT frame is authenticated (see {@code NotificationWebSocketConfig}). This
 * takes effect before the identity context's catch-all chain via {@code @Order},
 * so Identity internals are not modified and no other endpoint is affected.
 * Authentication is not weakened: broker subscriptions require an authenticated
 * session, which only a valid CONNECT can establish.
 */
@Configuration
public class NotificationWebSocketSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain notificationWebSocketSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/ws/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
