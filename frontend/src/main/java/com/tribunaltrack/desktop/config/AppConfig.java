package com.tribunaltrack.desktop.config;

import java.net.URI;
import java.util.Objects;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Runtime configuration for the desktop client. The backend base URL can be overridden
 * (without a rebuild) via the {@code TRIBUNALTRACK_API_BASE_URL} environment variable or
 * the {@code tribunaltrack.api.baseUrl} JVM system property. Otherwise the app uses the
 * server saved from the sign-in screen or the packaged default
 * ({@code tribunaltrack.api.defaultBaseUrl}). When neither is present it falls back to the
 * local development default.
 */
public final class AppConfig {

    public static final String DEFAULT_BASE_URL = "http://localhost:8081";
    private static final String DEFAULT_BASE_URL_PROPERTY = "tribunaltrack.api.defaultBaseUrl";
    public static final String API_PREFIX = "/api/v1";
    private static final String SERVER_ADDRESS = "serverAddress";
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]");

    private final String baseUrl;

    public AppConfig(String baseUrl) {
        Objects.requireNonNull(baseUrl, "baseUrl");
        String trimmed = baseUrl.trim();
        this.baseUrl = trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    public static AppConfig fromEnvironment() {
        String override = serverAddressOverride();
        if (override != null) {
            return new AppConfig(override);
        }
        return new AppConfig(preferences().get(SERVER_ADDRESS, defaultBaseUrl()));
    }

    static String defaultBaseUrl() {
        String value = System.getProperty(DEFAULT_BASE_URL_PROPERTY);
        return value == null || value.isBlank() ? DEFAULT_BASE_URL : value.trim();
    }

    public static String serverAddressOverride() {
        String value = System.getenv("TRIBUNALTRACK_API_BASE_URL");
        if (value == null || value.isBlank()) {
            value = System.getProperty("tribunaltrack.api.baseUrl");
        }
        return value == null || value.isBlank() ? null : value;
    }

    public static void saveServerAddress(String address) {
        AppConfig config = forServerAddress(address);
        Preferences settings = preferences();
        settings.put(SERVER_ADDRESS, config.baseUrl());
        try {
            settings.flush();
        } catch (BackingStoreException e) {
            throw new IllegalStateException("Could not save the server address on this device.", e);
        }
    }

    static AppConfig forServerAddress(String address) {
        String value = address.trim();
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Enter a server address such as https://tribunal.example.org.", e);
        }

        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535
                || !(uri.getPath().isEmpty() || uri.getPath().equals("/"))) {
            throw new IllegalArgumentException("Enter a server address such as https://tribunal.example.org.");
        }
        boolean https = "https".equalsIgnoreCase(uri.getScheme());
        boolean localHttp = "http".equalsIgnoreCase(uri.getScheme())
                && LOOPBACK_HOSTS.stream().anyMatch(host -> host.equalsIgnoreCase(uri.getHost()));
        if (!https && !localHttp) {
            throw new IllegalArgumentException("Use an HTTPS server address. HTTP is available for local development.");
        }
        return new AppConfig(value);
    }

    private static Preferences preferences() {
        return Preferences.userNodeForPackage(AppConfig.class);
    }

    public String baseUrl() {
        return baseUrl;
    }

    /** Resolves an API path (e.g. {@code /api/v1/auth/login}) against the base URL. */
    public String resolve(String path) {
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        return baseUrl + (path.startsWith("/") ? path : "/" + path);
    }
}
