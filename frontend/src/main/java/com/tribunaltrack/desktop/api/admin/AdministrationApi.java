package com.tribunaltrack.desktop.api.admin;

import com.tribunaltrack.desktop.api.ApiClient;
import com.tribunaltrack.desktop.api.ApiException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** Existing read-only user, role and paged audit resources; no credential mutations. */
public final class AdministrationApi {
    public record Account(Long id, String username, String displayName, String email, String role,
            boolean enabled, boolean locked, Instant lastLoginAt) {}
    public record Role(Long id, String name, String description, List<String> permissions) {}
    public record AuditEntry(String id, Long userId, Instant timestamp, String tableName, String recordId,
            String action, String outcome, String errorCode, String errorMessage) {}
    public record AuditPage(List<AuditEntry> content, int page, int size, long totalElements, int totalPages) {}
    private final ApiClient client;
    public AdministrationApi(ApiClient client) { this.client = client; }
    public List<Account> accounts(String token) throws ApiException {
        Account[] result = client.getJson("/api/v1/users", Account[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
    public List<Role> roles(String token) throws ApiException {
        Role[] result = client.getJson("/api/v1/roles", Role[].class, token);
        return result == null ? List.of() : List.copyOf(Arrays.asList(result));
    }
    public AuditPage audit(int page, String token) throws ApiException {
        return client.getJson("/api/v1/audit?page=" + Math.max(0, page) + "&size=50", AuditPage.class, token);
    }
}
