package com.tribunaltrack.identity.infra.security;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

/**
 * Loads the RS256 key pair from PEM resources named by {@link JwtProperties}
 * (Blueprint §9: RS256 asymmetric keys; checklist §3/§6). Holds the parsed keys
 * as an application-scoped bean so parsing happens once at startup.
 *
 * <p>The private key signs access tokens; the public key verifies them, so
 * downstream verifiers never need the signing secret.
 */
@Configuration
public class RsaKeyProvider {

    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;

    public RsaKeyProvider(JwtProperties properties, ResourceLoader resourceLoader) {
        this.privateKey = loadPrivateKey(resourceLoader, properties.privateKeyLocation());
        this.publicKey = loadPublicKey(resourceLoader, properties.publicKeyLocation());
    }

    public RSAPrivateKey privateKey() {
        return privateKey;
    }

    public RSAPublicKey publicKey() {
        return publicKey;
    }

    private static RSAPrivateKey loadPrivateKey(ResourceLoader loader, String location) {
        requireLocation(location, "security.jwt.private-key-location");
        byte[] der = pemBytes(loader.getResource(location), "PRIVATE KEY");
        try {
            PrivateKey key = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(der));
            return (RSAPrivateKey) key;
        } catch (Exception e) {
            throw new IllegalStateException("Unable to parse RSA private key from " + location, e);
        }
    }

    private static RSAPublicKey loadPublicKey(ResourceLoader loader, String location) {
        requireLocation(location, "security.jwt.public-key-location");
        byte[] der = pemBytes(loader.getResource(location), "PUBLIC KEY");
        try {
            PublicKey key = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(der));
            return (RSAPublicKey) key;
        } catch (Exception e) {
            throw new IllegalStateException("Unable to parse RSA public key from " + location, e);
        }
    }

    private static void requireLocation(String location, String property) {
        if (location == null || location.isBlank()) {
            throw new IllegalStateException(
                    property + " must be configured (no default key material is shipped)");
        }
        // A value that still contains a ${...} token means the external property
        // (e.g. JWT_PRIVATE_KEY_LOCATION) was not supplied, so Spring left the
        // placeholder literal. Fail fast with a clear message rather than treating
        // it as a resource path.
        if (location.contains("${")) {
            throw new IllegalStateException(property + " is unresolved (" + location
                    + "); set the corresponding environment variable "
                    + "(e.g. JWT_PRIVATE_KEY_LOCATION / JWT_PUBLIC_KEY_LOCATION) "
                    + "or use scripts/run-local.sh for local development");
        }
    }

    /** Reads a PEM resource, strips its armour, and Base64-decodes the body. */
    private static byte[] pemBytes(Resource resource, String kind) {
        if (!resource.exists()) {
            throw new IllegalStateException(
                    "RSA key resource not found: " + resource.getDescription());
        }
        try (InputStream in = resource.getInputStream()) {
            String pem = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String base64 = pem
                    .replace("-----BEGIN " + kind + "-----", "")
                    .replace("-----END " + kind + "-----", "")
                    .replaceAll("\\s", "");
            return Base64.getDecoder().decode(base64);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to read RSA key resource: " + resource.getDescription(), e);
        }
    }
}
