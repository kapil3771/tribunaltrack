package com.tribunaltrack.shared.persistence;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Enables Spring Data JPA auditing so {@link BaseEntity} audit columns are
 * populated on insert/update (Blueprint §14, checklist §7).
 *
 * <p>The {@link AuditorAware} bean resolves the acting principal from the Spring
 * Security context (wired by the Identity context, Sprint 2). Authenticated
 * requests record the principal's username; unauthenticated flows (startup,
 * scheduler, migrations) fall back to the {@code "system"} sentinel so audit
 * columns are never null. Depends only on the Spring Security framework, not on
 * any bounded context.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class AuditingConfig {

    /** Sentinel principal used when no authenticated security context exists. */
    static final String SYSTEM_PRINCIPAL = "system";

    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null
                    || !authentication.isAuthenticated()
                    || "anonymousUser".equals(authentication.getPrincipal())) {
                return Optional.of(SYSTEM_PRINCIPAL);
            }
            String name = authentication.getName();
            return Optional.of(name == null || name.isBlank() ? SYSTEM_PRINCIPAL : name);
        };
    }
}
